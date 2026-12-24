package main

import (
	"strconv"
	"strings"
	"testing"
	"time"
)

func TestRoomLifecycle(t *testing.T) {
	s := server("key")
	must := func(got, want string) {
		t.Helper()
		if got != want {
			t.Fatalf("got %q, want %q", got, want)
		}
	}
	now := int64(100_000)
	host, guest, extra := makePeer(), makePeer(), makePeer()
	must(s.rooms.receive(host, "HELLO "+protocol+" NEW wrong 0", now), "KEY")
	must(s.rooms.receive(host, "HELLO "+protocol+" NEW key 0", now), "")
	seat := strings.Fields(<-host.queue)
	code, token := seat[1], seat[3]
	must(s.rooms.receive(guest, "HELLO "+protocol+" JOIN "+code, now), "")
	must(s.rooms.receive(extra, "HELLO "+protocol+" JOIN "+code, now), "FULL")
	resumed := makePeer()
	must(s.rooms.receive(resumed, "HELLO "+protocol+" BACK "+code+" "+token, now+1), "")
	must(s.rooms.receive(host, "P 1", now+2), "QUIT")
	must(s.rooms.receive(resumed, "R 0 1", now+10), "")
	must(s.rooms.receive(resumed, "R 0 1", now+11), "")
	r := s.rooms.rooms[code]
	if r.round != 0 || r.start != 0 {
		t.Fatalf("repeated ready started round: round=%d start=%d", r.round, r.start)
	}
	must(s.rooms.receive(guest, "R 0 1", now+20), "")
	if r.round != 1 || r.start != now+20+3500 {
		t.Fatalf("ready both: round=%d start=%d", r.round, r.start)
	}
	must(s.rooms.receive(resumed, "R 1 1", now+25), "")
	must(s.rooms.receive(guest, "F 0 100", now+30), "")
	if r.round != 1 || r.start != now+20+3500 || r.score[0] != pending || r.score[1] != pending {
		t.Fatalf("duplicate or stale round changed state: round=%d start=%d score=%v", r.round, r.start, r.score)
	}
	t1 := r.start + 5000
	for _, p := range []*peer{resumed, guest} {
		must(s.rooms.receive(p, "S 1 5000 1 6 64 68 11 32 0", t1), "")
	}
	must(s.rooms.receive(resumed, "F 1 5000", t1), "")
	must(s.rooms.receive(guest, "F 1 5000", t1), "")
	if !r.complete() || r.score[0] != 5000 || r.score[1] != 5000 {
		t.Fatalf("finish scores: %v", r.score)
	}
	t2 := t1 + 100
	must(s.rooms.receive(resumed, "R 1 1", t2), "")
	must(s.rooms.receive(guest, "R 1 1", t2), "")
	if r.round != 2 || r.start != t2+3500 || r.score[0] != pending || r.score[1] != pending {
		t.Fatalf("rematch: round=%d start=%d score=%v", r.round, r.start, r.score)
	}
}

func TestResume(t *testing.T) {
	s := server("key")
	h := &s.rooms
	must := func(got, want string) {
		if got != want {
			t.Fatalf("got %q want %q", got, want)
		}
	}
	p0, p1 := makePeer(), makePeer()
	now := int64(1000)
	must(h.receive(p0, "HELLO "+protocol+" NEW key 0", now), "")
	var r *room
	for _, r = range h.rooms {
	}
	tok := r.seats[0].token
	bad := []byte(tok)
	bad[0] ^= 1
	must(h.receive(p1, "HELLO "+protocol+" BACK "+r.code+" "+string(bad), now), "GONE")
	must(h.receive(p1, "HELLO "+protocol+" JOIN "+r.code, now), "")
	h.receive(p0, "R 0 1", now)
	h.receive(p1, "R 0 1", now)
	if r.round != 1 || r.start != now+3500 {
		t.Fatal("countdown")
	}
	down := now + 1000
	h.disconnected(p0, down)
	if r.start != 0 || r.seats[0].peer != nil || r.score[0] != pending {
		t.Fatal("countdown drop")
	}
	back := down + grace - 1
	p0 = makePeer()
	must(h.receive(p0, "HELLO "+protocol+" BACK "+r.code+" "+tok, back), "")
	if r.seats[0].peer != p0 || r.seats[0].lost != 0 || r.start != 0 {
		t.Fatal("resume")
	}
	h.receive(p0, "R 1 1", back)
	h.receive(p1, "R 1 1", back)
	if r.round != 2 || r.start != back+3500 {
		t.Fatal("restart")
	}
	start := r.start
	mid := start + 100
	h.disconnected(p0, mid)
	if r.start != start {
		t.Fatal("race drop")
	}
	p0 = makePeer()
	must(h.receive(p0, "HELLO "+protocol+" BACK "+r.code+" "+tok, mid+500), "")
	if r.start != start || r.seats[0].peer != p0 {
		t.Fatal("race resume")
	}
	h.disconnected(p0, mid+1000)
	h.sweep(mid + 1000 + grace)
	if r.score[0] != forfeit || r.seats[0].token != "" {
		t.Fatal("grace forfeit")
	}
	h.sweep(start + raceLimit + grace)
	if r.score[1] != forfeit {
		t.Fatal("race forfeit")
	}
}

func TestSimultaneousJoin(t *testing.T) {
	h := &hub{rooms: map[string]*room{}, hostKey: "k"}
	host := makePeer()
	if got := h.receive(host, "HELLO "+protocol+" NEW k 0", 1); got != "" {
		t.Fatal(got)
	}
	code := host.room.code
	start, out := make(chan struct{}), make(chan string, 2)
	for _, p := range []*peer{makePeer(), makePeer()} {
		go func(p *peer) {
			<-start
			out <- h.receive(p, "HELLO "+protocol+" JOIN "+code, 2)
		}(p)
	}
	close(start)
	counts := map[string]int{}
	for i := 0; i < 2; i++ {
		counts[<-out]++
	}
	if counts[""] != 1 || counts["FULL"] != 1 {
		t.Fatalf("results: %v", counts)
	}
}

func TestFinishRequiresGate(t *testing.T) {
	const course = 3
	h := &hub{}
	p := makePeer()
	r := &room{roundState: newRound(), course: course, code: "TEST"}
	r.seats[0].peer = p
	p.room, p.index = r, 0

	if r.round != 0 || r.start != 0 {
		t.Fatalf("initial round = %d, start = %d", r.round, r.start)
	}
	voteAt := int64(1000)
	r.vote(0, true, voteAt)
	r.vote(1, true, voteAt)
	if r.round != 1 || r.start == 0 {
		t.Fatalf("ready round = %d, start = %d", r.round, r.start)
	}

	finishAt, finishMS := r.start+1000, 1000
	r.seats[0].last = sample{gates: 0}
	if got := h.receive(p, "F 1 1000", finishAt); got != "TIME" {
		t.Fatalf("early finish = %q", got)
	}
	if r.score[0] != pending {
		t.Fatalf("early score = %d", r.score[0])
	}
	r.seats[0].last.gates = gates[course]
	if got := h.receive(p, "F 1 1000", finishAt); got != "" {
		t.Fatalf("finish = %q", got)
	}
	if r.score[0] != finishMS {
		t.Fatalf("score = %d", r.score[0])
	}
}

func TestExpiry(t *testing.T) {
	h := &hub{rooms: map[string]*room{}, hostKey: "k"}
	const ttl = int64(2 * time.Hour / time.Millisecond)
	add := func(now int64) string {
		p := makePeer()
		if res := h.receive(p, "HELLO "+protocol+" NEW k 0", now); res != "" {
			t.Fatalf("admit at %d: %q", now, res)
		}
		return p.room.code
	}
	old, recent := add(1000), add(2000)
	h.sweep(1000 + ttl)
	if h.rooms[old] != nil {
		t.Fatal("expired room retained")
	}
	if h.rooms[recent] == nil {
		t.Fatal("newer room removed")
	}
	fresh := add(1000 + ttl)
	h.sweep(1000 + ttl)
	if h.rooms[fresh] == nil {
		t.Fatal("fresh room removed")
	}
}

func TestDuelRoom(t *testing.T) {
	s := server("key")
	must := func(got, want string) {
		t.Helper()
		if got != want {
			t.Fatalf("got %q, want %q", got, want)
		}
	}
	drain := func(p *peer) {
		for {
			select {
			case <-p.queue:
			default:
				return
			}
		}
	}
	now := int64(100_000)
	host, guest := makePeer(), makePeer()
	must(s.rooms.receive(host, "HELLO "+protocol+" NEW key "+strconv.Itoa(duelMap), now), "")
	seat := strings.Fields(<-host.queue)
	if seat[0] != "SEAT" || seat[5] != strconv.Itoa(duelMap) {
		t.Fatalf("duel seat: %v", seat)
	}
	code := seat[1]
	must(s.rooms.receive(guest, "HELLO "+protocol+" JOIN "+code, now), "")
	r := s.rooms.rooms[code]
	if !r.duel || r.course != duelMap || r.score[0] != 0 || r.score[1] != 0 {
		t.Fatalf("duel room: duel=%v course=%d score=%v", r.duel, r.course, r.score)
	}
	drain(host)
	drain(guest)
	must(s.rooms.receive(host, "R 0 1", now), "")
	must(s.rooms.receive(guest, "R 0 1", now), "")
	if r.round != 1 || r.start != now+3500 || r.score[0] != 0 || r.score[1] != 0 {
		t.Fatalf("duel start: round=%d start=%d score=%v", r.round, r.start, r.score)
	}
	// A rematch vote is ignored while the duel is still running.
	must(s.rooms.receive(host, "R 1 1", now+4000), "")
	if r.round != 1 || r.start != now+3500 {
		t.Fatal("duel restarted mid-match")
	}
	drain(host)
	drain(guest)
	t1 := r.start + 1000
	must(s.rooms.receive(host, "E 1 P 1 2 3 0.5 64 1", t1), "")
	line := strings.Fields(<-guest.queue)
	if len(line) != 9 || line[0] != "E" || line[2] != "P" || line[3] != "1" {
		t.Fatalf("relayed duel frame: %v", line)
	}
	for i := 0; i < duelKills; i++ {
		must(s.rooms.receive(host, "K 1", t1+int64(i)), "")
		drain(host)
		drain(guest)
	}
	if !r.complete() || r.score[0] != duelKills {
		t.Fatalf("duel complete: score=%v", r.score)
	}
	must(s.rooms.receive(host, "K 1", t1+200), "")
	if r.score[0] != duelKills {
		t.Fatal("kill beyond the cap")
	}
	drain(host)
	drain(guest)
	must(s.rooms.receive(host, "R 1 1", t1+300), "")
	drain(host)
	must(s.rooms.receive(guest, "R 1 1", t1+300), "")
	if r.round != 2 || r.score[0] != 0 || r.score[1] != 0 || r.start != t1+300+3500 {
		t.Fatalf("duel rematch: round=%d start=%d score=%v", r.round, r.start, r.score)
	}
	drain(host)
	drain(guest)
	must(s.rooms.receive(guest, "K 2", r.start+1000), "")
	if r.score[1] != 1 || r.score[0] != 0 {
		t.Fatalf("guest kill: %v", r.score)
	}
	drain(host)
	drain(guest)
	must(s.rooms.receive(host, "D 2", r.start+1100), "")
	if r.score[1] != duelKills {
		t.Fatalf("duel forfeit: %v", r.score)
	}
}

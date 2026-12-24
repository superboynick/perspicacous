package main

import (
	"crypto/subtle"
	"fmt"
	"strings"
	"sync"
	"time"
)

const (
	protocol  = "port1"
	roomLimit = 24
	raceLimit = 600000
	grace     = 12000
	pending   = -2
	forfeit   = -1
	duelMap   = 6
)

var gates = [...]int{6, 9, 10, 10, 13, 15}

// A socket owns one seat until a successful resume supersedes it. All state
// transitions are serialized here. Network I/O never runs under the hub lock.
type hub struct {
	sync.Mutex
	rooms   map[string]*room
	hostKey string
}

type seat struct {
	peer  *peer
	token string
	lost  int64
	last  sample
}

type room struct {
	roundState
	course int
	duel   bool
	code   string
	born   int64
	seats  [2]seat
}

func (r *room) broadcast() {
	present, online, ready := 0, 0, 0
	for i, s := range r.seats {
		if s.token != "" {
			present |= 1 << i
		}
		if s.peer != nil {
			online |= 1 << i
		}
		if r.ready[i] {
			ready |= 1 << i
		}
	}
	status := fmt.Sprintf("ROOM %d %d %d %d %d %d %d", r.round, r.start, present, online, ready, r.score[0], r.score[1])
	for _, s := range r.seats {
		if s.peer != nil {
			s.peer.send(status)
		}
	}
}

func (h *hub) admit(p *peer, f []string, now int64) string {
	if len(f) < 4 || f[0] != "HELLO" {
		return "FORMAT"
	}
	if f[1] != protocol {
		return "VERSION"
	}
	var r *room
	var index int
	switch f[2] {
	case "NEW":
		if len(f) != 5 || subtle.ConstantTimeCompare([]byte(f[3]), []byte(h.hostKey)) != 1 {
			return "KEY"
		}
		if len(h.rooms) >= roomLimit {
			return "BUSY"
		}
		code, err := roomCode()
		if err != nil || h.rooms[code] != nil {
			return "BUSY"
		}
		course, ok := number(f[4], duelMap)
		if !ok {
			return "COURSE"
		}
		r = &room{roundState: newRound(), code: code, born: now, course: int(course), duel: int(course) == duelMap}
		if r.duel {
			r.roundState.duel = true
			r.roundState.score = [2]int{0, 0}
		}
	case "JOIN":
		if len(f) != 4 {
			return "FORMAT"
		}
		r = h.rooms[f[3]]
		if r == nil || r.seats[0].peer == nil {
			return "GONE"
		}
		if r.seats[1].token != "" || r.start != 0 && !r.complete() {
			return "FULL"
		}
		if r.complete() {
			old := r.round
			r.roundState = newRound()
			r.round = old
			if r.duel {
				r.roundState.duel = true
				r.roundState.score = [2]int{0, 0}
			}
		}
		index = 1
	case "BACK":
		if len(f) != 5 || len(f[4]) != 32 {
			return "FORMAT"
		}
		r = h.rooms[f[3]]
		if r == nil {
			return "GONE"
		}
		index = -1
		for i, s := range r.seats {
			if subtle.ConstantTimeCompare([]byte(f[4]), []byte(s.token)) == 1 {
				index = i
			}
		}
		if index < 0 {
			return "GONE"
		}
	default:
		return "FORMAT"
	}
	s := &r.seats[index]
	if s.token == "" {
		id, err := ticket()
		if err != nil {
			return "BUSY"
		}
		s.token = id
	} else if s.peer != nil {
		// A mobile connection can leave an old half-open socket behind.
		s.peer.stop()
	} else if now-s.lost >= grace {
		return "GONE"
	}
	h.rooms[r.code] = r
	s.peer = p
	s.lost = 0
	p.room, p.index = r, index
	p.send(fmt.Sprintf("SEAT %s %d %s %d %d", r.code, index, s.token, now, r.course))
	r.broadcast()
	return ""
}

// Empty string means continue, QUIT closes cleanly. A stale round is ignored
// so that an in-flight packet cannot affect a rematch.
func (h *hub) receive(p *peer, line string, now int64) string {
	f := strings.Split(line, " ")
	h.Lock()
	defer h.Unlock()
	if p.room == nil {
		return h.admit(p, f, now)
	}
	r, i := p.room, p.index
	if r.seats[i].peer != p {
		return "QUIT"
	}
	if line == "QUIT" {
		h.leave(r, i, now)
		return "QUIT"
	}
	if len(f) < 2 {
		return "FORMAT"
	}
	if f[0] == "P" && len(f) == 2 {
		if _, ok := number(f[1], 1<<60); !ok {
			return "FORMAT"
		}
		p.send(fmt.Sprintf("T %s %d", f[1], now))
		return ""
	}
	n, ok := number(f[1], 1<<31-1)
	if !ok {
		return "FORMAT"
	}
	if int(n) != r.round {
		return ""
	}
	if f[0] == "R" && len(f) == 3 && (f[2] == "0" || f[2] == "1") {
		if r.start != 0 && (r.seats[0].token == "" || r.seats[1].token == "") {
			return ""
		}
		if r.vote(i, f[2] == "1", now) {
			if int(n) != r.round {
				for j := range r.seats {
					r.seats[j].last = sample{}
				}
			}
			r.broadcast()
		}
		return ""
	}
	if r.duel {
		if r.start == 0 || r.complete() {
			return ""
		}
		elapsed := now - r.start
		if elapsed < 0 || elapsed > raceLimit+grace {
			return ""
		}
		switch f[0] {
		case "K":
			// A client claims one kill. Hits are resolved on the players' own
			// machines, as with the race splits; the room only tallies them.
			if len(f) != 2 {
				return "FORMAT"
			}
			if r.score[i] < duelKills {
				r.score[i]++
				r.broadcast()
			}
		case "D":
			// Leaving mid-duel hands the round to the other seat.
			if len(f) != 2 {
				return "FORMAT"
			}
			if r.score[1-i] < duelKills {
				r.score[1-i] = duelKills
				r.broadcast()
			}
		case "E":
			// Duel traffic (poses, hits, spawn notices) is relayed verbatim.
			if len(f) < 3 || len(f) > 12 || len(line) > 360 {
				return "FORMAT"
			}
			if other := r.seats[1-i].peer; other != nil {
				other.send(line)
			}
		default:
			return "FORMAT"
		}
		return ""
	}
	if r.start == 0 || r.score[i] != pending {
		return ""
	}
	elapsed := now - r.start
	if elapsed < -250 || elapsed > raceLimit+grace {
		return ""
	}
	switch f[0] {
	case "D":
		if len(f) != 2 {
			return "FORMAT"
		}
		r.score[i] = forfeit
		r.broadcast()
	case "F":
		if len(f) != 3 {
			return "FORMAT"
		}
		ms, ok := number(f[2], raceLimit)
		// Clock skew is bounded, and a disconnected runner has a short window
		// to resubmit the exact local split when their seat comes back.
		if !ok || elapsed < 0 || ms < 500 || ms > elapsed+300 || ms < elapsed-grace || r.seats[i].last.gates != gates[r.course] {
			return "TIME"
		}
		r.score[i] = int(ms)
		r.broadcast()
	case "S":
		s, ok := parseSample(f[2:])
		if !ok {
			return "FORMAT"
		}
		if s.gates > gates[r.course] {
			return "FORMAT"
		}
		last := r.seats[i].last
		if s.elapsed < last.elapsed || s.attempt < last.attempt || int64(s.elapsed) > elapsed+300 {
			return ""
		}
		r.seats[i].last = s
		if other := r.seats[1-i].peer; other != nil {
			other.send(line)
		}
	default:
		return "FORMAT"
	}
	return ""
}

func (h *hub) disconnected(p *peer, now int64) {
	h.Lock()
	defer h.Unlock()
	r := p.room
	if r == nil || r.seats[p.index].peer != p {
		return
	}
	s := &r.seats[p.index]
	s.peer = nil
	s.lost = now
	r.loseLink(now)
	r.broadcast()
}

func (h *hub) leave(r *room, i int, now int64) {
	r.loseLink(now)
	r.seats[i] = seat{}
	if r.seats[1-i].token == "" {
		delete(h.rooms, r.code)
		return
	}
	if r.duel {
		if r.start != 0 && !r.complete() && r.score[1-i] < duelKills {
			r.score[1-i] = duelKills
		}
	} else if r.start != 0 && r.score[i] == pending {
		r.score[i] = forfeit
	}
	r.broadcast()
}

func (h *hub) sweep(now int64) {
	h.Lock()
	defer h.Unlock()
	for _, r := range h.rooms {
		for i, s := range r.seats {
			if s.peer == nil && s.token != "" && now-s.lost >= grace {
				h.leave(r, i, now)
			}
		}
		if r.start > 0 && now-r.start >= raceLimit+grace && !r.complete() {
			if r.duel {
				lead := 0
				if r.score[1] > r.score[0] {
					lead = 1
				}
				r.score[lead] = duelKills
			} else {
				for i, v := range r.score {
					if v == pending {
						r.score[i] = forfeit
					}
				}
			}
			r.broadcast()
		}
		if now-r.born >= int64(2*time.Hour/time.Millisecond) {
			for i, s := range r.seats {
				if s.peer != nil {
					s.peer.send("ERR EXPIRED")
					s.peer.stop()
				}
				r.seats[i] = seat{}
			}
			delete(h.rooms, r.code)
		}
	}
}

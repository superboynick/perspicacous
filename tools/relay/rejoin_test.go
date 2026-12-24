package main

import (
	"strings"
	"testing"
)

func TestCloseBeforeStart(t *testing.T) {
	h := &hub{rooms: map[string]*room{}, hostKey: "k"}
	p0, p1 := makePeer(), makePeer()
	if e := h.receive(p0, "HELLO "+protocol+" NEW k 0", 1000); e != "" {
		t.Fatal(e)
	}
	code := strings.Fields(<-p0.queue)[1]
	if e := h.receive(p1, "HELLO "+protocol+" JOIN "+code, 1000); e != "" {
		t.Fatal(e)
	}
	for _, p := range []*peer{p0, p1} {
		if e := h.receive(p, "R 0 1", 1000); e != "" {
			t.Fatal(e)
		}
	}
	r := h.rooms[code]
	if r.round != 1 || r.start != 4500 {
		t.Fatalf("round=%d start=%d", r.round, r.start)
	}
	h.disconnected(p1, 1500)
	if r.start != 0 || r.ready != [2]bool{} {
		t.Fatalf("drop: start=%d ready=%v", r.start, r.ready)
	}
	if e := h.receive(p0, "R 1 1", 2000); e != "" {
		t.Fatal(e)
	}
	if !r.ready[0] || r.ready[1] || r.start != 0 || r.round != 1 {
		t.Fatalf("ready=%v start=%d round=%d", r.ready, r.start, r.round)
	}
}

func TestRejoinAfterFinish(t *testing.T) {
	h := &hub{rooms: map[string]*room{}, hostKey: "k"}
	p0, p1 := makePeer(), makePeer()
	if e := h.receive(p0, "HELLO "+protocol+" NEW k 0", 1000); e != "" {
		t.Fatal(e)
	}
	code := strings.Fields(<-p0.queue)[1]
	if e := h.receive(p1, "HELLO "+protocol+" JOIN "+code, 1000); e != "" {
		t.Fatal(e)
	}
	for _, p := range []*peer{p0, p1} {
		if e := h.receive(p, "R 0 1", 1000); e != "" {
			t.Fatal(e)
		}
	}
	r := h.rooms[code]
	oldToken := r.seats[1].token
	for _, p := range []*peer{p0, p1} {
		if e := h.receive(p, "D 1", 6000); e != "" {
			t.Fatal(e)
		}
	}
	if !r.complete() || r.score != [2]int{forfeit, forfeit} {
		t.Fatalf("score=%v", r.score)
	}
	if e := h.receive(p1, "QUIT", 6000); e != "QUIT" {
		t.Fatalf("quit=%q", e)
	}
	p2 := makePeer()
	if e := h.receive(p2, "HELLO "+protocol+" JOIN "+code, 7000); e != "" {
		t.Fatal(e)
	}
	if r.seats[1].token == "" || r.seats[1].token == oldToken || r.round != 1 || r.start != 0 || r.score != [2]int{pending, pending} {
		t.Fatal("replacement seat did not reset")
	}
	if e := h.receive(p1, "R 1 1", 7000); e != "QUIT" {
		t.Fatalf("stale peer=%q", e)
	}
	if e := h.receive(p2, "R 0 1", 7000); e != "" {
		t.Fatal(e)
	}
	if e := h.receive(p2, "F 1 1000", 7000); e != "" {
		t.Fatal(e)
	}
	if r.round != 1 || r.start != 0 || r.ready[1] || r.score[1] != pending {
		t.Fatalf("stale packet round=%d start=%d ready=%v score=%v", r.round, r.start, r.ready, r.score)
	}
}

func TestResumeAroundFinish(t *testing.T) {
	h := &hub{rooms: map[string]*room{}, hostKey: "k"}
	p0, p1 := makePeer(), makePeer()
	if e := h.receive(p0, "HELLO "+protocol+" NEW k 0", 1000); e != "" {
		t.Fatal(e)
	}
	code := strings.Fields(<-p0.queue)[1]
	if e := h.receive(p1, "HELLO "+protocol+" JOIN "+code, 1000); e != "" {
		t.Fatal(e)
	}
	for _, p := range []*peer{p0, p1} {
		if e := h.receive(p, "R 0 1", 1000); e != "" {
			t.Fatal(e)
		}
	}
	r := h.rooms[code]
	// Host crossed just before disconnecting. Guest crosses while offline.
	t0 := r.start + 599000
	if e := h.receive(p0, "S 1 599000 1 6 0 1 2 3 4", t0); e != "" {
		t.Fatal(e)
	}
	if e := h.receive(p0, "F 1 599000", t0); e != "" {
		t.Fatal(e)
	}
	if e := h.receive(p1, "S 1 598000 1 5 0 1 2 3 4", t0); e != "" {
		t.Fatal(e)
	}
	tok0, tok1 := r.seats[0].token, r.seats[1].token
	h.disconnected(p0, t0)
	h.disconnected(p1, t0)
	// The seat must still be recoverable just inside the 12-second grace period.
	late := t0 + grace - 1
	p0b, p1b := makePeer(), makePeer()
	if e := h.receive(p0b, "HELLO "+protocol+" BACK "+code+" "+tok0, late); e != "" {
		t.Fatal(e)
	}
	if e := h.receive(p1b, "HELLO "+protocol+" BACK "+code+" "+tok1, late); e != "" {
		t.Fatal(e)
	}
	if r.score != [2]int{599000, pending} {
		t.Fatalf("lost the acknowledged finish on resume: %v", r.score)
	}
	if e := h.receive(p0, "F 1 599000", late); e != "QUIT" {
		t.Fatalf("stale finish=%q", e)
	}
	if e := h.receive(p0b, "F 1 598999", late); e != "" {
		t.Fatal(e)
	}
	// Repeating the last pose must not lose the final gate.
	for i := 0; i < 2; i++ {
		if e := h.receive(p1b, "S 1 600000 1 6 0 1 2 3 4", late); e != "" {
			t.Fatal(e)
		}
	}
	if e := h.receive(p1b, "F 1 600000", late); e != "" {
		t.Fatal(e)
	}
	if e := h.receive(p1b, "F 1 590000", late); e != "" {
		t.Fatal(e)
	}
	if !r.complete() || r.score != [2]int{599000, 600000} {
		t.Fatalf("score=%v complete=%v", r.score, r.complete())
	}
}

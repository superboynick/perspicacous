package main

import "testing"

func TestRound(t *testing.T) {
	r := newRound()
	if r.round != 0 || r.start != 0 || r.ready != [2]bool{} || r.score != [2]int{-2, -2} {
		t.Fatal("init")
	}
	if !r.vote(0, true, 10) || r.round != 0 || r.start != 0 {
		t.Fatal("vote0")
	}
	if !r.vote(1, true, 20) || r.round != 1 || r.start != 3520 || r.ready != [2]bool{} || r.score != [2]int{-2, -2} {
		t.Fatal("next")
	}
	if r.vote(0, false, 30) {
		t.Fatal("locked")
	}
	r.loseLink(100)
	if r.start != 0 || r.ready != [2]bool{} {
		t.Fatal("cancel")
	}
	if !r.vote(0, true, 200) || !r.vote(1, true, 300) || r.round != 2 || r.start != 3800 {
		t.Fatal("reschedule")
	}
	r.loseLink(3800)
	if r.start != 3800 || r.vote(0, true, 3800) {
		t.Fatal("started")
	}
	r.score[0], r.score[1] = 1, 2
	if !r.complete() || !r.vote(0, true, 3900) || r.start != 3800 {
		t.Fatal("settled")
	}
	r.vote(1, true, 4000)
	if r.round != 3 || r.start != 7500 || r.score != [2]int{-2, -2} || r.ready != [2]bool{} {
		t.Fatal("settled next")
	}
}

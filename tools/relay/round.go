package main

const duelKills = 6

type roundState struct {
	round int
	start int64
	ready [2]bool
	score [2]int
	duel  bool
}

func newRound() roundState {
	return roundState{score: [2]int{pending, pending}}
}

func (s *roundState) complete() bool {
	if s.duel {
		return s.score[0] >= duelKills || s.score[1] >= duelKills
	}
	return s.score[0] != pending && s.score[1] != pending
}

func (s *roundState) vote(seat int, on bool, now int64) bool {
	if seat < 0 || seat > 1 {
		return false
	}
	if s.start != 0 && !s.complete() {
		return false
	}
	s.ready[seat] = on
	if !s.ready[0] || !s.ready[1] {
		return true
	}
	s.round++
	s.start = now + 3500
	if s.duel {
		s.score = [2]int{0, 0}
	} else {
		s.score = [2]int{pending, pending}
	}
	s.ready = [2]bool{}
	return true
}

func (s *roundState) loseLink(now int64) {
	s.ready = [2]bool{}
	if s.start > now {
		s.start = 0
	}
}

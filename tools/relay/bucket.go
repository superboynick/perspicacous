package main

import "time"

const capacity, rate = 50.0, 32.0

type bucket struct {
	tokens float64
	last   time.Time
	ready  bool
}

func (b *bucket) allow(now time.Time) bool {
	if !b.ready {
		b.ready, b.tokens, b.last = true, capacity, now
	} else if d := now.Sub(b.last).Seconds(); d > 0 {
		b.tokens += d * rate
		if b.tokens > capacity {
			b.tokens = capacity
		}
		b.last = now
	}
	if b.tokens < 1 {
		return false
	}
	b.tokens--
	return true
}

package main

import (
	"sync"
	"time"
)

const limit, maxGate, window = 40, 256, time.Minute

type gate struct {
	mu sync.Mutex
	m  map[string]*sourceWindow
}
type sourceWindow struct {
	start time.Time
	n     int
}

func (g *gate) allow(ip string, now time.Time) bool {
	g.mu.Lock()
	defer g.mu.Unlock()
	if g.m == nil {
		g.m = make(map[string]*sourceWindow)
	}
	for k, b := range g.m {
		if now.Sub(b.start) >= window {
			delete(g.m, k)
		}
	}
	if b := g.m[ip]; b != nil {
		if b.n >= limit {
			return false
		}
		b.n++
		return true
	}
	if len(g.m) >= maxGate {
		return false
	}
	g.m[ip] = &sourceWindow{start: now, n: 1}
	return true
}

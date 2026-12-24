package main

import (
	"testing"
	"time"
)

func TestGate(t *testing.T) {
	t0 := time.Unix(0, 0)
	var g gate
	for i := 0; i < limit; i++ {
		if !g.allow("a", t0) {
			t.Fatalf("allow %d", i)
		}
	}
	if g.allow("a", t0) {
		t.Fatal("limit exceeded")
	}
	if !g.allow("a", t0.Add(window)) || len(g.m) != 1 {
		t.Fatal("expiry/reset")
	}
	var h gate
	t1 := t0.Add(window)
	for i := 0; i < maxGate; i++ {
		if !h.allow(string(rune(i)), t1) {
			t.Fatalf("fill %d", i)
		}
	}
	if h.allow("overflow", t1) {
		t.Fatal("capacity")
	}
	if !h.allow("overflow", t1.Add(window)) || len(h.m) != 1 {
		t.Fatal("reclaim")
	}
	var c gate
	ch := make(chan bool, 100)
	for i := 0; i < 100; i++ {
		go func() { ch <- c.allow("c", t0) }()
	}
	n := 0
	for i := 0; i < 100; i++ {
		if <-ch {
			n++
		}
	}
	if n != limit {
		t.Fatalf("concurrent %d", n)
	}
}

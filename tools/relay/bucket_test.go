package main

import (
	"testing"
	"time"
)

func TestBucket(t *testing.T) {
	var b bucket
	now := time.Unix(0, 0)
	for i := 0; i < 50; i++ {
		if !b.allow(now) {
			t.Fatal(i)
		}
	}
	if b.allow(now) {
		t.Fatal("over capacity")
	}
	if b.allow(now.Add(-time.Hour)) {
		t.Fatal("rollback refilled")
	}
	got := 0
	for b.allow(now.Add(100 * time.Millisecond)) {
		got++
	}
	if got != 3 {
		t.Fatal(got)
	}
}

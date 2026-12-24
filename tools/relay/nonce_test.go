package main

import (
	"strings"
	"testing"
)

func TestRoomCode(t *testing.T) {
	s, err := roomCode()
	if err != nil || len(s) != 8 || strings.IndexFunc(s, func(r rune) bool { return !strings.ContainsRune(alphabet, r) }) >= 0 {
		t.Fatal(s, err)
	}
}
func TestTicket(t *testing.T) {
	s, err := ticket()
	const u = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
	if err != nil || len(s) != 32 || strings.IndexFunc(s, func(r rune) bool { return !strings.ContainsRune(u, r) }) >= 0 {
		t.Fatal(s, err)
	}
}

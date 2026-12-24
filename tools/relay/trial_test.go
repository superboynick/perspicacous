package main

import (
	"net"
	"testing"
	"time"
)

func TestPublicDeadline(t *testing.T) {
	for _, name := range []string{"127.0.0.1", "::1", "192.168.2.8", "10.0.0.1", "172.16.0.12", "100.64.0.1", "100.127.255.255", "fc00::12"} {
		if external(&net.TCPAddr{IP: net.ParseIP(name)}) {
			t.Fatalf("%s should remain local", name)
		}
	}
	for _, name := range []string{"203.0.113.8", "100.63.255.255", "100.128.0.0", "172.32.0.1", "2001:db8::12"} {
		if !external(&net.TCPAddr{IP: net.ParseIP(name)}) {
			t.Fatalf("%s requires the public deadline", name)
		}
	}
	if _, err := publicDeadline("tomorrow"); err == nil {
		t.Fatal("malformed deadline accepted")
	}
	if v, e := publicDeadline(""); e != nil || !v.IsZero() {
		t.Fatal("unconfigured deadline")
	}
	if v, e := publicDeadline("2030-01-01T00:00:00Z"); e != nil || v.Year() != 2030 {
		t.Fatal("missing deadline")
	}
}

// Give local in-memory streams fake addresses. No external network access is needed.
type addressed struct {
	net.Conn
	address string
}

func (c addressed) RemoteAddr() net.Addr { return &net.TCPAddr{IP: net.ParseIP(c.address)} }

type simulated struct {
	net.Listener
	clients chan net.Conn
}

func (s simulated) Accept() (net.Conn, error) {
	v, ok := <-s.clients
	if !ok {
		return nil, net.ErrClosed
	}
	return v, nil
}
func TestTrialWindow(t *testing.T) {
	raw := simulated{clients: make(chan net.Conn, 3)}
	l := limitConnections(raw, 3)
	makeClient := func(address string) net.Conn {
		server, client := net.Pipe()
		raw.clients <- addressed{server, address}
		client.SetReadDeadline(time.Now().Add(time.Second))
		return client
	}
	l.until = time.Now().Add(70 * time.Millisecond)
	first := makeClient("203.0.113.10")
	defer first.Close()
	established, err := l.Accept()
	if err != nil {
		t.Fatal(err)
	}
	defer established.Close()
	var one [1]byte
	if _, e := first.Read(one[:]); e == nil {
		t.Fatal("expected close")
	} else if ne, ok := e.(net.Error); ok && ne.Timeout() {
		t.Fatal("link survived cutoff")
	}
	late := makeClient("2001:db8::3")
	defer late.Close()
	lan := makeClient("192.168.2.8")
	defer lan.Close()
	close(raw.clients)
	kept, err := l.Accept()
	if err != nil || external(kept.RemoteAddr()) {
		t.Fatal("late guest admitted or LAN refused")
	}
	kept.Close()
	if _, e := late.Read(one[:]); e == nil {
		t.Fatal("late public connection stayed open")
	} else if ne, ok := e.(net.Error); ok && ne.Timeout() {
		t.Fatal("late guest timed out")
	}
}

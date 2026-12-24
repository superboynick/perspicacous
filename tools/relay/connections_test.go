package main

import (
	"net"

	"testing"
	"time"
)

func TestConnections(t *testing.T) {
	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		t.Fatal(err)
	}
	defer ln.Close()
	ll := limitConnections(ln, 1)
	ch := make(chan net.Conn, 4)
	go func() {
		for {
			c, err := ll.Accept()
			if err != nil {
				return
			}
			ch <- c
		}
	}()
	dial := func() net.Conn {
		c, err := net.DialTimeout("tcp", ln.Addr().String(), time.Second)
		if err != nil {
			t.Fatal(err)
		}
		return c
	}
	wait := func() net.Conn {
		select {
		case c := <-ch:
			return c
		case <-time.After(time.Second):
			t.Fatal("accept timeout")
			return nil
		}
	}
	closed := func(c net.Conn) bool {
		c.SetReadDeadline(time.Now().Add(time.Second))
		var b [1]byte
		_, err := c.Read(b[:])
		ne, ok := err.(net.Error)
		return err != nil && !(ok && ne.Timeout())
	}
	c1 := dial()
	s1 := wait()
	c2 := dial()
	if !closed(c2) {
		t.Fatal("over-limit connection stayed open")
	}
	s1.Close()
	c3 := dial()
	s3 := wait()
	s1.Close()
	c4 := dial()
	if !closed(c4) {
		t.Fatal("double Close released extra quota")
	}
	c1.Close()
	c2.Close()
	c3.Close()
	c4.Close()
	s3.Close()
}

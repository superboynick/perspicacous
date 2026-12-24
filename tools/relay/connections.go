package main

import (
	"net"
	"sync"
	"time"
)

type limitedListener struct {
	net.Listener
	until time.Time
	slots chan struct{}
}

type limitedConn struct {
	net.Conn
	expiry *time.Timer
	once   sync.Once
	err    error
	slots  chan struct{}
}

func publicDeadline(value string) (time.Time, error) {
	if value == "" {
		return time.Time{}, nil
	}
	return time.Parse(time.RFC3339, value)
}

// Keep LAN and the owner's private mesh usable when the public trial ends.
// Evaluate at the TCP boundary so a long-lived WebSocket also expires.
func external(address net.Addr) bool {
	addr, ok := address.(*net.TCPAddr)
	if !ok {
		return true
	}
	if addr.IP.IsLoopback() || addr.IP.IsPrivate() {
		return false
	}
	v4 := addr.IP.To4()
	return !(v4 != nil && v4[0] == 100 && v4[1]&192 == 64)
}

func limitConnections(listener net.Listener, limit int) *limitedListener {
	if limit < 0 {
		limit = 0
	}
	return &limitedListener{
		Listener: listener,
		slots:    make(chan struct{}, limit),
	}
}

func (l *limitedListener) Accept() (net.Conn, error) {
	for {
		conn, err := l.Listener.Accept()
		if err != nil {
			return nil, err
		}
		restricted := !l.until.IsZero() && external(conn.RemoteAddr())
		if restricted && !time.Now().Before(l.until) {
			conn.Close()
			continue
		}
		select {
		case l.slots <- struct{}{}:
			wrap := &limitedConn{Conn: conn, slots: l.slots}
			if restricted {
				wrap.expiry = time.AfterFunc(time.Until(l.until), func() { conn.Close() })
			}
			return wrap, nil
		default:
			_ = conn.Close()
		}
	}
}

func (c *limitedConn) Close() error {
	c.once.Do(func() {
		if c.expiry != nil {
			c.expiry.Stop()
		}
		c.err = c.Conn.Close()
		<-c.slots
	})
	return c.err
}

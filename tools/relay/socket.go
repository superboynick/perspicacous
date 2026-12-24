package main

import (
	"net"
	"net/http"
	"strings"
	"sync"
	"time"

	"github.com/gorilla/websocket"
)

var started = time.Now()

func uptime() int64 { return time.Since(started).Milliseconds() + 1 }

type peer struct {
	room  *room
	index int
	queue chan string
	done  chan struct{}
	once  sync.Once
}

func makePeer() *peer {
	return &peer{queue: make(chan string, 32), done: make(chan struct{})}
}

func (p *peer) stop() { p.once.Do(func() { close(p.done) }) }
func (p *peer) send(s string) {
	select {
	case p.queue <- s:
	default:
		p.stop()
	}
}

func (p *peer) writeLoop(ws *websocket.Conn) {
	defer ws.Close()
	for {
		select {
		case <-p.done:
			return
		case s := <-p.queue:
			ws.SetWriteDeadline(time.Now().Add(time.Second))
			if ws.WriteMessage(websocket.TextMessage, []byte(s)) != nil || strings.HasPrefix(s, "ERR ") {
				return
			}
		}
	}
}

type gameServer struct {
	rooms  hub
	limits gate
	active chan struct{}
}

func server(hostKey string) *gameServer {
	return &gameServer{rooms: hub{rooms: make(map[string]*room), hostKey: hostKey}, active: make(chan struct{}, 64)}
}

// Only the desktop game connects. Browser origins, cookies and URL tokens
// are unnecessary. Authentication is in the first bounded WSS message.
var upgrade = websocket.Upgrader{
	ReadBufferSize: 1024, WriteBufferSize: 1024, HandshakeTimeout: 4 * time.Second,
	CheckOrigin: func(r *http.Request) bool { return len(r.Header.Values("Origin")) == 0 },
}

func (s *gameServer) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Cache-Control", "no-store")
	if r.Method != http.MethodGet || r.URL.RawQuery != "" || r.ContentLength != 0 || len(r.TransferEncoding) != 0 {
		http.NotFound(w, r)
		return
	}
	if r.URL.Path == "/health" {
		w.Header().Set("Content-Type", "text/plain")
		w.Write([]byte("cutline " + protocol + "\n"))
		return
	}
	if r.URL.Path != "/cutline/v1" || !websocket.IsWebSocketUpgrade(r) {
		http.NotFound(w, r)
		return
	}
	ip, _, err := net.SplitHostPort(r.RemoteAddr)
	if err != nil || !s.limits.allow(ip, time.Now()) {
		http.Error(w, "busy", http.StatusTooManyRequests)
		return
	}
	select {
	case s.active <- struct{}{}:
		defer func() { <-s.active }()
	default:
		http.Error(w, "busy", http.StatusServiceUnavailable)
		return
	}
	ws, err := upgrade.Upgrade(w, r, nil)
	if err != nil {
		return
	}
	ws.SetReadLimit(256)
	ws.SetReadDeadline(time.Now().Add(5 * time.Second))
	p := makePeer()
	go p.writeLoop(ws)
	defer func() { s.rooms.disconnected(p, uptime()) }()
	var rate bucket
	for {
		t, b, err := ws.ReadMessage()
		if err != nil {
			p.stop()
			return
		}
		if t != websocket.TextMessage || !rate.allow(time.Now()) {
			p.send("ERR RATE")
			return
		}
		for _, v := range b {
			if v < 32 || v > 126 {
				p.send("ERR FORMAT")
				return
			}
		}
		result := s.rooms.receive(p, string(b), uptime())
		if result != "" {
			if result == "QUIT" {
				p.stop()
			} else {
				p.send("ERR " + result)
			}
			return
		}
		ws.SetReadDeadline(time.Now().Add(6 * time.Second))
	}
}

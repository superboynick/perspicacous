// cutline-relay hosts short-lived two-player races. All rooms live in memory.
// The only persistent data is this instance's certificate and host permission.
package main

import (
	"crypto/ecdsa"
	"crypto/elliptic"
	"crypto/rand"
	"crypto/sha256"
	"crypto/tls"
	"crypto/x509"
	"crypto/x509/pkix"
	"encoding/base64"
	"encoding/pem"
	"errors"
	"flag"
	"fmt"
	"io"
	"log"
	"math/big"
	"net"
	"net/http"
	"os"
	"path/filepath"
	"regexp"
	"strings"
	"time"
)

var label = regexp.MustCompile(`^[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?$`)

func provision(dir string, addresses []string) error {
	if len(addresses) < 1 || len(addresses) > 5 {
		return errors.New("provide 1 to 5 endpoints")
	}
	key, err := ecdsa.GenerateKey(elliptic.P256(), rand.Reader)
	if err != nil {
		return err
	}
	serial, err := rand.Int(rand.Reader, new(big.Int).Lsh(big.NewInt(1), 128))
	if err != nil {
		return err
	}
	now := time.Now()
	cert := &x509.Certificate{
		SerialNumber: serial, Subject: pkix.Name{CommonName: "CUTLINE private relay"},
		NotBefore: now.Add(-time.Hour), NotAfter: now.AddDate(2, 0, 0),
		KeyUsage:              x509.KeyUsageDigitalSignature,
		ExtKeyUsage:           []x509.ExtKeyUsage{x509.ExtKeyUsageServerAuth},
		BasicConstraintsValid: true,
		IPAddresses:           []net.IP{net.IPv4(127, 0, 0, 1), net.IPv6loopback},
	}
	for _, addr := range addresses {
		host, port, err := net.SplitHostPort(addr)
		if err != nil || len(host) > 253 {
			return errors.New("need host:port or [IPv6]:port")
		}
		if n, ok := number(port, 65535); !ok || n < 1 {
			return errors.New("invalid port")
		}
		if ip := net.ParseIP(host); ip != nil {
			cert.IPAddresses = append(cert.IPAddresses, ip)
		} else {
			for _, part := range strings.Split(host, ".") {
				if !label.MatchString(part) {
					return errors.New("invalid host")
				}
			}
			cert.DNSNames = append(cert.DNSNames, host)
		}
	}
	der, err := x509.CreateCertificate(rand.Reader, cert, cert, &key.PublicKey, key)
	if err != nil {
		return err
	}
	priv, err := x509.MarshalPKCS8PrivateKey(key)
	if err != nil {
		return err
	}
	secret, err := ticket()
	if err != nil {
		return err
	}
	sum := sha256.Sum256(der)
	pin := base64.RawURLEncoding.EncodeToString(sum[:])
	config := fmt.Sprintf("CUT1 %s %s NEW-%s\n", strings.Join(addresses, ","), pin, secret)
	if len(config) > 768 {
		return errors.New("address list too long")
	}
	if err = os.MkdirAll(dir, 0700); err != nil {
		return err
	}
	for _, file := range []struct {
		name string
		data []byte
	}{
		{"relay.key", pem.EncodeToMemory(&pem.Block{Type: "PRIVATE KEY", Bytes: priv})},
		{"relay.crt", pem.EncodeToMemory(&pem.Block{Type: "CERTIFICATE", Bytes: der})},
		{"host.key", []byte(secret)},
		{"cutline-relay.txt", []byte(config)},
	} {
		f, err := os.OpenFile(filepath.Join(dir, file.name), os.O_WRONLY|os.O_CREATE|os.O_EXCL, 0600)
		if err != nil {
			return err
		}
		_, err = f.Write(file.data)
		closeErr := f.Close()
		if err != nil {
			return err
		}
		if closeErr != nil {
			return closeErr
		}
	}
	return nil
}

func run() error {
	dir := flag.String("dir", "/certs", "private settings directory")
	addr := flag.String("listen", ":34403", "WSS address")
	init := flag.Bool("init", false, "create relay files from host:port arguments and exit")
	flag.Parse()
	if *init {
		return provision(*dir, flag.Args())
	}
	secret, err := os.ReadFile(filepath.Join(*dir, "host.key"))
	if err != nil || len(secret) != 32 {
		return errors.New("missing host key, run -init in a new directory")
	}
	relay := server(string(secret))
	go func() {
		for range time.Tick(500 * time.Millisecond) {
			relay.rooms.sweep(uptime())
		}
	}()
	srv := &http.Server{
		Addr: *addr, Handler: relay, ReadHeaderTimeout: 4 * time.Second,
		ReadTimeout: 5 * time.Second, WriteTimeout: 5 * time.Second,
		IdleTimeout: 5 * time.Second, MaxHeaderBytes: 4096,
		TLSConfig: &tls.Config{MinVersion: tls.VersionTLS13},
		ErrorLog:  log.New(io.Discard, "", 0),
	}
	cutoff, err := publicDeadline(os.Getenv("CUTLINE_PUBLIC_UNTIL"))
	if err != nil {
		return err
	}
	listener, err := net.Listen("tcp", *addr)
	if err != nil {
		return err
	}
	limited := limitConnections(listener, 96)
	limited.until = cutoff
	log.Print("CUTLINE relay ready, protocol ", protocol)
	return srv.ServeTLS(limited, filepath.Join(*dir, "relay.crt"), filepath.Join(*dir, "relay.key"))
}

func main() {
	if err := run(); err != nil {
		log.Fatal(err)
	}
}

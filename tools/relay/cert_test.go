package main

import (
	"bytes"
	"crypto/tls"
	"crypto/x509"
	"encoding/pem"
	"os"
	"path/filepath"
	"testing"
	"time"
)

func TestProvision(t *testing.T) {
	dir := t.TempDir()
	addrs := []string{"127.0.0.2:34403", "[2001:db8::1]:34403", "relay.example.com:34403"}
	if err := provision(dir, addrs); err != nil {
		t.Fatal(err)
	}
	certPath, keyPath := filepath.Join(dir, "relay.crt"), filepath.Join(dir, "relay.key")
	certPEM, err := os.ReadFile(certPath)
	if err != nil {
		t.Fatal(err)
	}
	block, _ := pem.Decode(certPEM)
	if block == nil {
		t.Fatal("certificate PEM missing")
	}
	cert, err := x509.ParseCertificate(block.Bytes)
	if err != nil {
		t.Fatal(err)
	}
	if time.Now().Before(cert.NotBefore) || time.Now().After(cert.NotAfter) {
		t.Fatal("certificate outside validity period")
	}
	for _, host := range []string{"127.0.0.1", "::1", "127.0.0.2", "2001:db8::1", "relay.example.com"} {
		if err := cert.VerifyHostname(host); err != nil {
			t.Errorf("SAN %q: %v", host, err)
		}
	}
	if _, err := tls.LoadX509KeyPair(certPath, keyPath); err != nil {
		t.Fatal(err)
	}
	keyBefore, err := os.ReadFile(keyPath)
	if err != nil {
		t.Fatal(err)
	}
	if err := provision(dir, []string{"other.example.com:443"}); err == nil {
		t.Fatal("repeated provision succeeded")
	}
	certAfter, err := os.ReadFile(certPath)
	if err != nil {
		t.Fatal(err)
	}
	keyAfter, err := os.ReadFile(keyPath)
	if err != nil {
		t.Fatal(err)
	}
	if !bytes.Equal(certPEM, certAfter) || !bytes.Equal(keyBefore, keyAfter) {
		t.Fatal("repeated provision changed files")
	}
	for _, bad := range []string{"relay.example.com", "relay.example.com:0", "bad_host:443", ":443", "relay.example.com:65536"} {
		if err := provision(t.TempDir(), []string{bad}); err == nil {
			t.Errorf("invalid address %q accepted", bad)
		}
	}
}

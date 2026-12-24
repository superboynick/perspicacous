package main

import "testing"

func TestParseSample(t *testing.T) {
	base := []string{"0", "1", "0", "0", "0", "0", "0", "0"}
	set := func(i int, v string) []string {
		f := append([]string(nil), base...)
		f[i] = v
		return f
	}
	tests := []struct {
		name string
		in   []string
		want bool
	}{
		{"min", base, true}, {"max", []string{"600000", "9999", "3", "127", "-255.999", "255.999", "-255.999", "9999.999"}, true},
		{"pose64", set(3, "64"), true}, {"exp", set(4, "2.55e2"), true},
		{"expSigned", set(5, "-1.5e+1"), true}, {"dotExp", set(6, ".5e1"), true},
		{"len7", base[:7], false}, {"len9", append(append([]string{}, base...), "0"), false},
		{"elapsedLow", set(0, "-1"), false}, {"elapsedHigh", set(0, "600001"), false},
		{"attemptLow", set(1, "0"), false}, {"attemptHigh", set(1, "10000"), false},
		{"gatesLow", set(2, "-1"), false}, {"gatesHigh", set(2, "16"), false},
		{"poseGap", set(3, "1"), false}, {"pose63", set(3, "63"), false}, {"pose128", set(3, "128"), false},
		{"intSyntax", set(0, "1.0"), false}, {"intOverflow", set(0, "99999999999999999999"), false},
		{"xLimit", set(4, "256"), false}, {"yLimit", set(5, "-256"), false},
		{"zLimit", set(6, "256.0"), false}, {"yawLimit", set(7, "10000"), false},
		{"xyzFloat32", set(4, "255.99999999"), false}, {"yawFloat32", set(7, "9999.99999"), false},
		{"nan", set(4, "NaN"), false}, {"infinity", set(5, "Infinity"), false}, {"negInf", set(6, "-Inf"), false},
		{"expOverflow", set(4, "1e309"), false}, {"expBad", set(4, "1e"), false},
		{"expLimit", set(4, "2.56e2"), false},
		{"hexFloat", set(4, "0x1p2"), false}, {"hexInt", set(5, "0x10"), false},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			if _, ok := parseSample(tt.in); ok != tt.want {
				t.Fatalf("got %v, want %v", ok, tt.want)
			}
		})
	}
}

func TestNumber(t *testing.T) {
	cases := []struct {
		s         string
		max, want int64
		ok        bool
	}{
		{"0", 0, 0, true}, {"42", 99, 42, true}, {"007", 7, 7, true}, {"100", 99, 0, false},
		{"", 9, 0, false}, {"-1", 9, 0, false}, {"+1", 9, 0, false}, {" 1", 9, 0, false}, {"1 ", 9, 0, false},
		{"1e2", 100, 0, false}, {"9223372036854775808", 9223372036854775807, 0, false},
		{"9223372036854775807", 9223372036854775807, 9223372036854775807, true},
	}
	for _, c := range cases {
		if got, ok := number(c.s, c.max); got != c.want || ok != c.ok {
			t.Fatalf("number(%q,%d)=(%d,%v), want (%d,%v)", c.s, c.max, got, ok, c.want, c.ok)
		}
	}
}

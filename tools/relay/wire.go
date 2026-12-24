package main

import (
	"math"
	"regexp"
	"strconv"
)

type sample struct {
	elapsed, attempt, gates, pose int
	x, y, z, yaw                  float64
}

var decimal = regexp.MustCompile(`^[+-]?(\d+(\.\d*)?|\.\d+)([eE][+-]?\d+)?$`)

func parseSample(fields []string) (sample, bool) {
	var s sample
	if len(fields) != 8 {
		return s, false
	}
	ints := []*int{&s.elapsed, &s.attempt, &s.gates, &s.pose}
	for i, p := range ints {
		n, err := strconv.Atoi(fields[i])
		if err != nil {
			return sample{}, false
		}
		*p = n
	}
	if s.elapsed < 0 || s.elapsed > 600000 || s.attempt < 1 || s.attempt > 9999 ||
		s.gates < 0 || s.gates > 15 || (s.pose != 0 && (s.pose < 64 || s.pose > 127)) {
		return sample{}, false
	}
	floats := []*float64{&s.x, &s.y, &s.z, &s.yaw}
	limits := []float64{256, 256, 256, 10000}
	for i, p := range floats {
		f := fields[4+i]
		if !decimal.MatchString(f) {
			return sample{}, false
		}
		v, err := strconv.ParseFloat(f, 64)
		if err != nil || math.IsNaN(v) || math.IsInf(v, 0) || math.Abs(v) >= limits[i] {
			return sample{}, false
		}
		*p = v
	}
	return s, true
}

func number(s string, max int64) (int64, bool) {
	if max < 0 || s == "" {
		return 0, false
	}
	var n int64
	for i := 0; i < len(s); i++ {
		c := s[i]
		if c < '0' || c > '9' {
			return 0, false
		}
		d := int64(c - '0')
		if n > max/10 || (n == max/10 && d > max%10) {
			return 0, false
		}
		n = n*10 + d
	}
	return n, true
}

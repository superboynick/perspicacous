"""Small, sample-free instruments shared by the LAST BELL score and effects."""

from math import pi

import numpy as np
from scipy import signal

from audio_io import RATE

TAU = 2 * pi


def frames(seconds):
    return int(round(seconds * RATE))


def clock(seconds):
    return np.arange(frames(seconds)) / RATE


def hz(note):
    """Convert a MIDI note, possibly fractional, to hertz."""
    return 440 * 2 ** ((note - 69) / 12)


def peak(x):
    return np.max(np.abs(x))


def rms(x):
    return np.sqrt(np.mean(x ** 2))


def trim(x, attack=.002, release=.025):
    """Cosine shoulders. Every free-standing sound starts and ends at zero."""
    x = x.copy()
    for side, duration in ((x, attack), (x[::-1], release)):
        n = min(len(x), max(2, frames(duration)))
        side[:n] *= .5 - .5 * np.cos(np.linspace(0, pi, n))
    return x


def curve(t, *points):
    return np.interp(t, *zip(*points))


def shape(x, lo=0, hi=0, order=2):
    if lo and hi:
        mode, limits = 'bandpass', [lo, hi]
    elif lo:
        mode, limits = 'highpass', lo
    else:
        mode, limits = 'lowpass', hi
    filt = signal.butter(order, limits, btype=mode, fs=RATE, output='sos')
    return signal.sosfilt(filt, x, axis=0)


def noise(rng, t, lo, hi):
    x = shape(rng.standard_normal(len(t)), lo, hi)
    return x / max(.001, rms(x))


def stack(duration, *events):
    """Time, gain and a mono waveform. Used for composite one-shots."""
    x = np.zeros(frames(duration))
    for when, gain, sound in events:
        start = frames(when)
        section = x[start:start + len(sound)]
        section += gain * sound[:len(section)]
    return x


def arc(t, start, end, fall):
    """Phase of an exponential pitch sweep. Integrate Hz to keep pitch exact."""
    return TAU * (end * t + (start - end) * fall * (1 - np.exp(-t / fall)))


def drop(start, end, duration, fall=.035):
    t = clock(duration)
    x = np.sin(arc(t, start, end, fall)) * np.exp(-3 * t / duration)
    return trim(x, .0005)


def room(rng, seconds):
    """A short comb of early reflections followed by diffuse filtered noise."""
    t = clock(seconds)
    tail = noise(rng, t, 180, 4700) * np.exp(-7.6 * t / seconds)
    tail = trim(tail, min(.052, seconds / 4))
    tail *= .84 / np.linalg.norm(tail)
    for time, level in ((.012, .43), (.021, -.26), (.033, .24), (.045, .21)):
        tail[frames(time + rng.uniform(-.003, .003))] += level
    return tail


def bell(note, duration, bright=.6):
    """A cast bell. Slightly split modes make the tail slowly beat."""
    t = clock(duration)
    w = TAU * hz(note) * t
    x = np.zeros_like(t)
    modes = (
        (.500, .36, 3.6), (1, .93, 3.3), (1.197, .12, 4.2),
        (1.502, .29, 5), (2.002, .51, 5.2), (2.765, .19, 7),
        (3.036, .26, 7.4), (3.83, .17, 11), (4.175, .14, 12),
        (5.404, .12, 18), (6.224, .15, 21), (8.21, .085, 32),
    )
    for ratio, amp, decay in modes:
        if ratio * hz(note) > 14_000:
            continue
        amplitude = amp * (bright if ratio > 2 else 1)
        split = .68 * np.sin(ratio * w) + .32 * np.sin(1.003 * ratio * w)
        x += amplitude * split * np.exp(-t * decay / duration)
    return trim(x, .0014, .09)


def drum(rng, freq, duration=.47, snap=.34):
    """Stretched skin, short stick click and a hollow shell resonance."""
    t = clock(duration)
    phase = arc(t, freq * 1.54, freq, .021)
    skin = np.sin(phase) + .44 * np.sin(1.583 * phase + .37) * np.exp(-9 * t)
    shell = .26 * np.sin(2.128 * phase) + .084 * np.sin(3.89 * phase)
    stick = noise(rng, t, 850, 5800) * np.exp(-t * 112)
    x = (skin + shell * np.exp(-8 * t)) * np.exp(-4 * t / duration)
    return trim(np.tanh(1.28 * x + snap * stick), .0006, .022)


def pick(rng, note, duration, bend=0, hard=.74):
    """Bent double-course pluck. Shorter modes die first, leaving a round note."""
    t = clock(duration)
    f = hz(note)
    # Bridge attack, then an optional expressive bend into the target note.
    phase = arc(t, f * (1.012 + bend), f, .028)
    position = rng.uniform(.143, .238)
    tone = np.zeros_like(t)
    for k in range(1, min(19, int(13_500 / f))):
        # The pick position creates natural notches in the string spectrum.
        level = np.sin(pi * k * position) / (k ** (1.45 - .43 * hard))
        decay = 1.9 / duration + 1.65 + (.09 + .13 * (1 - hard)) * k ** 2
        wave = phase * k * (1 + .00006 * k * k)
        pair = .73 * np.sin(wave) + .27 * np.sin(wave * 1.0035 + .25)
        tone += level * pair * np.exp(-decay * t)
    plectrum = noise(rng, t, 1600, 8100) * np.exp(-95 * t)
    return trim(1.24 * tone + .19 * hard * plectrum, .0009, duration * .16)


def reed(rng, note, duration, bend=-.09):
    """Airy bamboo lead. A bent attack resolves into delayed vibrato."""
    t = clock(duration)
    f = hz(note)
    vibrato = .105 * np.sin(TAU * 5.38 * t) * np.minimum(1, t / .4)
    p = arc(t, f * (1 + bend), f, .044) + vibrato
    air = noise(rng, t, 2200, 7200)
    x = np.sin(p) + .28 * np.sin(2 * p + .65) + .085 * np.sin(3 * p + 1)
    x += air * (.038 + .115 * np.exp(-t * 23))
    x *= .68 + .2 * np.cos(TAU * .77 * t) + .057 * np.sin(5.38 * TAU * t)
    return trim(x, .039, min(.185, duration * .42))


def bass(note, duration, drive):
    """Stable sub plus a short, distorted octave and a detuned upper layer."""
    t = clock(duration)
    f = hz(note)
    p = arc(t, f * 1.12, f, .016)
    grit = np.sin(p * 2.006) + .41 * np.sin(p * 3.994 + np.sin(p * 2))
    buzz = np.tanh(grit * (1.3 + drive * 1.7))
    buzz = shape(buzz, 85, 1900 + 1300 * drive)
    sub = np.sin(p) + .19 * np.sin(3 * p + .25)
    x = sub + (.43 + .52 * drive) * buzz * np.exp(-t * 4.2)
    return trim(x * np.exp(-.86 * t), .003, .024)


def cloud(rng, chord, duration):
    """Slow bowed chord, with different beating rates for each voice."""
    t = clock(duration)
    tone = np.zeros_like(t)
    for i, note in enumerate(chord):
        w = TAU * hz(note) * t
        drift = .21 * np.sin(TAU * rng.uniform(.15, .4) * t)
        detune = rng.uniform(.001, .004)
        x = np.sin(w + drift) + .71 * np.sin(w * (1 - detune) + .35)
        x += .22 * np.sin(2 * w + 2.3 * drift) + .067 * np.sin(3 * w + 1.7)
        tone += x / (1.7 + i * .26)
    return trim(tone, min(.46, duration * .25), duration * .35)

"""Instruments for CUTLINE, WHITEOUT and BREAKLINE. No sample files are read."""

import numpy as np

from banks import plate
from dsp import TAU, arc, clock, frames, hz, noise, stack, trim
from score import Score


def keys(note, d, velocity=.72):
    """Electric piano. Harder hammer hits excite a brighter tine."""
    t = clock(d)
    p = TAU * hz(note) * t
    wobble = .12 * np.sin(TAU * 4.63 * t)
    strike = (1.46 + velocity) * np.exp(-8.12 * t) + .13
    tine = np.sin(p + strike * np.sin(2.003 * p))
    cabinet = .42 * np.sin(1.003 * p + .3 + wobble) + .18 * np.sin(2 * p + .1)
    x = (tine + cabinet) * np.exp(-t * (1.42 + 1.32 / d))
    return trim(x, .0027, min(.132, .28 * d))


def finger(note, d, slap=.46):
    """Palm-muted bass with a mild high attack and slowly detuning third partial."""
    t = clock(d)
    f = hz(note)
    p = arc(t, f * 1.091, f, .015)
    x = np.sin(p) + .52 * np.sin(2 * p + .32) + .275 * np.sin(3.006 * p)
    grit = slap * np.exp(-t * 13.65) * (np.sin(5 * p) + .51 * np.sin(7 * p))
    return trim(np.tanh(x + grit) * np.exp(-1.84 * t), .0011, min(.064, .38 * d))


def ice(note, d):
    """Glass bar with a soft crystalline attack and a high, wandering overtone."""
    t = clock(d)
    p = TAU * hz(note) * t
    x = np.sin(p + .117 * np.sin(TAU * 3.92 * t)) + .27 * np.sin(1.005 * p)
    if hz(note) < 1800:
        x += .41 * np.sin(2.751 * p) * np.exp(-10.8 * t)
        x += .156 * np.sin(5.482 * p) * np.exp(-26.2 * t)
    return trim(x * np.exp(-3.21 * t / d), .003, min(.112, .23 * d))


def polar(note, d, detune=0):
    """Bowed glass. Two fixed formants keep the upper voices soft and distant."""
    t = clock(d)
    f = hz(note + detune)
    p = TAU * f * t + .15 * np.sin(TAU * (4.4 + detune * 7) * t)
    x = .49 * np.sin(p) + .22 * np.sin(1.0052 * p + .69)
    for k in range(2, 9):
        level = .187 * np.exp(-((k * f - 486) / 297) ** 2)
        level += .062 * np.exp(-((k * f - 1340) / 491) ** 2)
        x += level * np.sin(k * p + .47 * k)
    x *= .79 + .19 * np.sin(TAU * (.64 + detune) * t)
    return trim(x, min(.31, .25 * d), min(.56, .38 * d))


def rotor(note, d, harsh=False, slide=0):
    """Sub, beating mid-range and an abrasive phase-modulated upper rotor."""
    t = clock(d)
    p = arc(t, hz(note + slide), hz(note), d * .184)
    phaser = .59 + .39 * np.sin(TAU * (4.06 if harsh else 1.72) * t + .38)
    modulator = np.sin(p * 2.013 + .31 * np.sin(p))
    grit = np.sin(2 * p + (1.43 if harsh else .74) * phaser * modulator)
    grit += .51 * np.sin(p * 3.974 + .6 * phaser) + .2 * np.sin(6.043 * p)
    x = np.sin(p) + (.84 if harsh else .42) * np.tanh(grit * 1.79)
    x += (.19 if harsh else .085) * np.sin(p * 7.999) * phaser
    return trim(x, .004, min(.068, d * .24))


def horn(note, d, bend=0, wide=.003, bright=.72):
    """Band-limited brass/saw lead. Harmonics follow the strength of the attack."""
    t = clock(d)
    f = hz(note)
    p = arc(t, hz(note + bend), f, .035)
    p += .094 * np.sin(TAU * 5.31 * t) * np.minimum(1, t / .24)
    x = np.zeros_like(t)
    for k in range(1, min(13, int(13_000 / f))):
        level = 1 / k ** (1.54 - .49 * bright)
        partial = np.sin(p * k) + .68 * np.sin(p * k * (1 + wide) + .28 * k)
        x += level * partial * np.exp(-k * .37 * t)
    return trim(np.tanh(.795 * x), .009, min(.097, d * .28))


def wood(note, d):
    t = clock(d)
    p = TAU * hz(note) * t
    x = np.sin(p) + .38 * np.sin(3.993 * p) * np.exp(-22 * t)
    x += .112 * np.sin(8.78 * p) * np.exp(-49 * t)
    return trim(x * np.exp(-4.1 * t / d), .0011, .036)


def pulse(note, d, width=.32):
    """Hollow pulse wave. The duty cycle travels slowly within each note."""
    t = clock(d)
    p = TAU * hz(note) * t
    x = np.zeros_like(t)
    duty = width + .037 * np.sin(TAU * 2.11 * t)
    for k in range(1, min(11, int(13_500 / hz(note)))):
        x += np.sin(p * k) * np.sin(np.pi * k * duty) / (k ** 1.26)
    return trim(x * np.exp(-2.5 * t), .001, min(.032, d * .33))


def drums(rng, kick_hz, tight):
    """Different skins and body pitches for each record. No shared drum loops."""
    kit = {}
    t = clock(.396)
    p = arc(t, 182 + 54 * tight, kick_hz, .0129 + .009 * (1 - tight))
    click = noise(rng, t, 1620, 6200) * np.exp(-t * 196)
    x = np.sin(p) + .21 * np.sin(2 * p) * np.exp(-t * 27)
    kit['k'] = trim(np.tanh(1.56 * x * np.exp(-11.56 * t) + .48 * click), .0004)
    t = clock(.295)
    shell = np.sin(arc(t, 322, 154 + 61 * tight, .018)) * np.exp(-21 * t)
    snares = noise(rng, t, 822, 8200) * np.exp(-(14 + 10 * tight) * t)
    kit['s'] = trim(np.tanh(.91 * shell + .71 * snares), .00065)
    clap = []
    for time, gain, d in ((0, .84, .024), (.009, .91, .022), (.021, .89, .023), (.032, .69, .173)):
        t = clock(d)
        x = noise(rng, t, 770, 4100) * np.exp(-5 * t / d)
        clap.append((time, gain, trim(x, .00051, .006)))
    kit['c'] = np.tanh(stack(.214, *clap))
    for name, d in (('h', .082), ('o', .261)):
        t = clock(d)
        x = noise(rng, t, 5180, 13_000)
        for ring in (5634, 7208, 8142, 9573):
            x += .21 * np.sin(TAU * ring * t)
        kit[name] = trim(x * np.exp(-4.36 * t / d), .0005)
    kit['r'] = plate(467 + tight * 212, .072, .33)
    t = clock(.433)
    kit['t'] = trim(np.sin(arc(t, 193, 91 + tight * 23, .027)) * np.exp(-10.4 * t))
    return kit


class Studio(Score):
    """Positions passed to bar helpers are sixteenth notes, numbered 0–15."""

    def __init__(self, name, seed, kick_hz, tight):
        super().__init__(name, seed)
        self.kit = drums(self.rng, kick_hz, tight)
        self.start = 0
        self.groove = 0

    def bar(self, index, swing=0):
        self.start = index * 4
        self.groove = swing

    def time(self, step):
        return self.start + step / 4 + (self.groove if step % 2 else 0)

    def stroke(self, kind, steps, gain, pan=0, wet=.081):
        for step in steps:
            human = self.rng.uniform(.893, 1.056) if kind in 'hrco' else 1
            at = self.time(step)
            if kind == 'k':
                self.pump(at)
            else:
                at += self.rng.uniform(-.009, .008)
            self.hit(at, self.kit[kind], gain * human, pan, wet)

    def play(self, step, x, level, pan=0, space=.17, delay=0):
        self.at(self.time(step), x, level, pan, space, delay)

    def wind(self, d, gain, rise=True, pan=.32):
        t = clock(d * self.beat)
        x = noise(self.rng, t, 1200, 8200) * (t / t[-1]) ** 2.7
        if rise:
            self.at(self.start - d, trim(x), gain, pan, .19)
        else:
            self.at(self.start, trim(x[::-1]), gain, pan, .19)

    def atmosphere(self, level):
        # Narrow, differently moving bands of air fade across the stereo field.
        t = clock(self.beat * self.bars * 4)
        for side in (1, -1):
            x = noise(self.rng, t, 141, 815)
            x += .23 * noise(self.rng, t, 1900, 7100)
            x *= .64 + .23 * np.sin(t * 1.22 + side) + .13 * np.cos(.43 * t)
            self.at(0, trim(x, 1.32, 1.22), level, .81 * side)

    def breakdown(self, at_bar, bars, reduction):
        """Pull the dry rhythm back, keeping the room tails above the gap."""
        start = frames(self.beat * 4 * at_bar)
        duration = frames(self.beat * 4 * bars)
        level = 1 - reduction * trim(np.ones(duration), .059, self.beat * 2.64)
        self.music[start:start + duration] *= level[:, None]
        self.pulse[start:start + duration] *= level[:, None]

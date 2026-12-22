"""The loop mixer and LAST BELL compositions. Times are in quarter notes."""

from math import sqrt

import numpy as np
from scipy import signal

from dsp import (
    RATE, TAU, arc, bass, bell, clock, cloud, drum, frames, hz, noise,
    pick, reed, room, shape, trim,
)


# BPM, bars in 4/4, integrated loudness target in LUFS.
TRACKS = {
    'menu': (80, 20, -21.5), 'chase': (150, 40, -18.2),
    'middle': (160, 40, -18.2), 'fury': (168, 40, -18.2),
    'cutline': (108, 24, -20.7),
    'snowfall': (135, 36, -18.9), 'avalanche': (175, 48, -18.3),
    'wake': (128, 32, -18.4), 'redline': (180, 48, -18.2),
}


class Score:
    """A circular tape. A note that hangs over the last bar rings into bar one."""

    def __init__(self, name, seed):
        self.name = name
        bpm, bars, _ = TRACKS[name]
        self.bars = bars
        self.beat = 60 / bpm
        self.n = frames(4 * bars * self.beat)
        self.rng = np.random.default_rng(seed)
        self.pulse = np.zeros((self.n, 2))
        self.music = np.zeros((self.n, 2))
        self.ambience = np.zeros(self.n)
        self.echo = np.zeros(self.n)
        self.duck = np.ones(self.n)

    def at(self, beat, sound, gain, pan=0, wet=0, delay=0, drums=False):
        cursor = frames(beat * self.beat) % self.n
        bus = self.pulse if drums else self.music
        for start in (cursor, 0):
            size = min(self.n - start, len(sound))
            if size == 0:
                break
            region = slice(start, start + size)
            x = gain * sound[:size]
            bus[region, 0] += sqrt(1 - pan) * x
            bus[region, 1] += sqrt(1 + pan) * x
            if wet:
                self.ambience[region] += wet * x
            if delay:
                self.echo[region] += delay * x
            sound = sound[size:]

    def hit(self, when, sample, gain, pan=0, wet=.08):
        self.at(when, sample, gain, pan, wet, drums=True)

    def pump(self, beat):
        # Duck the bass and melody at drum hits, with a short anticipatory ramp.
        t = clock(.194)
        reduction = trim(.52 * np.exp(-12.9 * t), .004, .04)
        start = frames(beat * self.beat - .004) % self.n
        indices = (np.arange(len(t)) + start) % self.n
        self.duck[indices] = np.minimum(self.duck[indices], 1 - reduction)

    def pluck(self, beat, note, gain, pan, beats=1, bend=0):
        length = max(.12, beats * self.beat)
        self.at(beat, pick(self.rng, note, length, bend), gain, pan, .22, .27)

    def finish(self, tail=1.14, tap_beats=.75, drive=.94, pre_roll=.012):
        is_menu = self.name == 'menu'
        for channel in (0, 1):
            # Late reflections wrap too. The delay voices alternate across the room.
            impulse = room(self.rng, 2.9 if is_menu else tail)
            space = signal.oaconvolve(self.ambience, impulse)
            space[:len(impulse) - 1] += space[self.n:]
            self.music[:, channel] += space[:self.n]
            echo = shape(self.echo, 360, 4800)
            for tap in range(1, 5):
                level = .55 ** (tap - 1) * (1 if tap % 2 == channel else .32)
                offset = frames(self.beat * (tap_beats if not is_menu else 1.5) * tap)
                self.music[:, channel] += level * np.roll(echo, offset)
        mix = self.music * self.duck[:, None] + self.pulse
        # Wrap both ends for mastering. Keep the melody clear on small speakers
        # without making the upper percussion or the 50 Hz drum louder.
        mix = shape(np.vstack((mix[-RATE:], mix, mix[:RATE])), 28, 16_500)
        presence = signal.butter(1, (237, 4150), 'bandpass', fs=RATE, output='sos')
        mix = .73 * mix + .74 * signal.sosfiltfilt(presence, mix, axis=0)
        mix = mix[RATE:-RATE]
        # A little tape saturation rounds the percussion without hard clipping.
        mix = np.tanh(mix * (.83 if is_menu else drive))
        # Put the codec edge just before the first downbeat. Keep it silent for
        # a fraction of a transient to avoid a nonzero DC step at an Ogg seek.
        mix = np.roll(mix, frames(pre_roll), axis=0)
        pad = frames(.001)
        mix[:pad] = mix[-pad:] = 0
        for channel in (0, 1):
            mix[pad:-pad, channel] = trim(mix[pad:-pad, channel], .005, .005)
            if is_menu:
                # A second shoulder softens the long sustained chord at the splice.
                mix[pad:-pad, channel] = trim(mix[pad:-pad, channel], .0027, .0027)
        return mix


def menu():
    """A roof above the clouds. Five four-bar breaths in D minor."""
    s = Score('menu', 1288)
    rng = s.rng
    t = np.arange(s.n) / RATE
    for side in (-1, 1):
        # Two independent wind layers drift at rates unrelated to the meter.
        wind = noise(rng, t, 100, 470) + .23 * noise(rng, t, 1300, 4600)
        swell = .61 + .19 * np.sin(t * .61 + side) + .17 * np.cos(t * 1.04 - side)
        s.at(0, trim(wind * swell, 1.5, 1.5), .039, .76 * side)

    harmony = (
        (38, 45, 53, 64), (34, 41, 50, 60), (31, 43, 50, 58),
        (36, 43, 52, 62), (33, 40, 55, 62),
    )
    # Short answers to the temple bell. The final two phrases borrow notes from
    # the faster score, but leave a full bar of air before changing harmony.
    phrases = (
        ((2, 62), (3.5, 69), (4, 74), (6.5, 72), (7, 69), (10, 65)),
        ((.5, 58), (2, 65), (3, 69), (5.5, 72), (6, 74), (8.5, 65)),
        ((1, 55), (2, 62), (4.5, 67), (6, 70), (7, 69), (8.5, 67), (12, 62)),
        ((.5, 60), (2, 67), (3, 72), (5, 76), (6.5, 74), (7, 72), (10, 67)),
        ((1, 57), (3, 64), (4, 69), (6.5, 67), (7, 65), (9, 64), (11, 57)),
    )
    for i, chord in enumerate(harmony):
        start = 16 * i
        for side in (-1, 1):
            s.at(start - .53, cloud(rng, chord, 14.8), .074, .54 * side, .25)
        s.at(start, bell(chord[0] + 12, 7.8, .47), .31, -.21, .46)
        s.hit(start, drum(rng, hz(chord[0]), 1.41, .1), .22, 0, .37)
        s.hit(start + 8, drum(rng, hz(chord[0]) * 1.5, .91, .1), .13, .35, .36)
        for k, (offset, note) in enumerate(phrases[i]):
            s.pluck(start + offset, note, .28 if k == 0 else .214, -.29, 2.3, -.026)
        for j, note in enumerate((chord[2] + 24, chord[1] + 36)):
            at = start + 10.1 + j * rng.uniform(.6, 1.4)
            s.at(at, bell(note, 2.52, .27), .064, rng.uniform(.23, .71), .61, .35)
    for at, note, duration in (
        (11, 69, 1.25), (12.5, 65, 1.55), (14, 62, 2.6),
        (24, 62, 1.98), (26, 65, .81), (27, 69, 2.86),
        (43, 67, 2.09), (45.5, 62, 2.43), (56, 72, .91),
        (57.5, 76, 1.04), (59, 74, 2.14), (61.5, 72, 1.46),
        (72, 69, 2.42), (75.5, 64, 2.53),
    ):
        s.at(at, reed(rng, note, duration * s.beat), .147, .27, .4, .36)
    return s.finish()


def kit(rng, heavy):
    """Build several performances of each stroke to avoid identical repeats."""
    t = clock(.386)
    phase = arc(t, 225 if heavy else 208, 49 if heavy else 54, .018)
    thump = np.sin(phase) * np.exp(-11.8 * t)
    click = noise(rng, t, 2500, 7200) * np.exp(-232 * t)
    kick = trim(np.tanh(1.66 * thump + .58 * click), .0004, .046)
    sounds = {'kick': [kick], 'snare': [], 'tick': [], 'hat': [], 'tom': [], 'rim': []}
    for i in range(5):
        t = clock(.298)
        skin = drum(rng, 174 + rng.uniform(-6, 6), .298, .3)
        rattle = noise(rng, t, 1160, 9700) * np.exp(-19 * t)
        slap = np.exp(-140 * (t % .011)) * np.exp(-39 * t)
        body = .8 * skin + rattle * (.53 + .47 * slap)
        sounds['snare'].append(trim(np.tanh(1.24 * body), .0006))
        for name, length in (('tick', .089), ('hat', .251)):
            t = clock(length)
            metal = noise(rng, t, 6150, 13_500)
            for f in (4241, 6724, 8090, 10714):
                metal += .16 * np.sin(TAU * (f + rng.uniform(-105, 105)) * t)
            sounds[name].append(trim(metal * np.exp(-4.52 * t / length), .0006))
        sounds['tom'].append(drum(rng, (73, 98, 110, 146, 196)[i], .484, .37))
        sounds['rim'].append(drum(rng, 389 + i * 17, .115, .46))
    return sounds


def middle():
    """Rope bridge. Alternating bronze and wood over a syncopated G-minor pulse."""
    s = Score('middle', 1724)
    rng = s.rng
    drumset = kit(rng, False)

    # Pairs of notes answer each other from opposite sides of the ravine.
    changes = (
        (31, 31, 39, 38, 31, 34, 36, 38),
        (31, 39, 34, 41, 31, 39, 36, 38),
        (39, 41, 31, 34, 36, 39, 38, 38),
        (31, 31, 36, 38, 39, 36, 38, 38),
        (31, 31, 39, 38, 31, 34, 36, 38),
    )
    call = (
        (74, 70, 67, 69, 70, 74), (79, 77, 74, 70, 69, 67),
        (75, 74, 70, 67, 70, 75), (76, 74, 69, 66, 69, 74),
        (79, 74, 70, 67, 69, 70), (77, 74, 70, 65, 70, 74),
        (75, 72, 67, 63, 67, 72), (74, 69, 66, 62, 66, 69),
    )
    for bar in range(s.bars):
        section, line = divmod(bar, 8)
        at = bar * 4
        root = changes[section][line]
        third = 3 if root in (31, 36) else 4
        open_space = 16 <= bar < 20
        # Three off-beat accents and the rim's delayed answer against a straight kick.
        kicks = (0, 9) if open_space else (0, 4, 8, 12)
        for i in kicks:
            s.hit(at + i / 4, drumset['kick'][0], .602 if i == 0 else .463, 0, .022)
            s.pump(at + i / 4)
        for i in ((8,) if open_space else (4, 12)):
            s.hit(at + i / 4 + .009, rng.choice(drumset['snare']), .376, -.077)
        for i in (2, 6, 10, 14):
            s.hit(at + i / 4, rng.choice(drumset['hat']), .06, .41, .14)
        for i, step in enumerate((0, 3, 6, 10, 13, 15)):
            gain = .216 if i % 3 == 0 else .132
            s.hit(at + step / 4 + .015, drumset['rim'][i % 4], gain, (-1) ** i * .51)
        if line in (3, 7):
            for i, step in enumerate((9, 11, 12, 13, 14, 15)):
                s.hit(at + step / 4, drumset['tom'][(4 - i) % 5], .222, -.45 + i * .19)
        if line % 4 == 0:
            s.at(at, bell(root + 24, 2.3), .206, -.28, .36, .36)
            t = clock(.91)
            wisp = noise(rng, t, 1860, 6900) * np.exp(-5.24 * t)
            s.at(at, trim(wisp), .096, .42, .23)

        bass_steps = (0, 6, 12) if open_space else (0, 3, 6, 8, 11, 14)
        for i, step in enumerate(bass_steps):
            offset = (0, 12, 7, 0, 7, 12)[i]
            length = s.beat * (1.2 if open_space else .6)
            gain = .22 if open_space else .327
            s.at(at + step / 4, bass(root + offset, length, .62), gain)

        if section in (0, 4):
            for i, (step, note) in enumerate(zip((0, 3, 6, 10, 12, 14), call[line])):
                time = at + step / 4
                if i in (0, 2, 5):
                    s.at(time, bell(note, .538, .36), .199, -.35, .255, .3)
                else:
                    s.pluck(time, note, .317, .36, .74, -.047)
                if section == 4:
                    s.pluck(time + .014, note - 12, .206, -.12, .795)
        elif section == 1:
            for i, offset in enumerate((12, 19, 24, 24 + third, 31, 24, 19, 12)):
                s.pluck(at + i / 2, root + offset, .296, -.39, .79)
            s.at(at + .72, reed(rng, root + 36, 2.66 * s.beat), .21, .36, .35, .29)
        elif section == 2:
            chord = (root + 12, root + 19, root + third + 24)
            s.at(at - .25, cloud(rng, chord, 5.11 * s.beat), .093, -.34, .194)
            for i, offset in enumerate((31, 36, 36 + third)):
                gain = .141 if open_space else .194
                s.at(at + 1.33 * i, reed(rng, root + offset, s.beat * 1.49),
                     gain, .26, .266, .39)
        else:
            for i, step in enumerate((0, 3, 6, 8, 11, 14)):
                note = root + (12, 19, 24, 12, 24 + third, 31)[i]
                s.pluck(at + step / 4, note, .294, -.37, .73)
                if i % 2 == 0:
                    s.at(at + step / 4 + .121, bell(note + 12, .698), .127, .32, .24)
        if line == 7:
            t = clock(s.beat * 4)
            s.at(at, trim(noise(rng, t, 800, 5500) * (t / t[-1]) ** 3),
                 .103, -.29, .22)
    return s.finish()


def percussion(s, samples, bar, heavy, break_bar):
    """Drive with syncopated bass drum, accented eighths and changing fills."""
    start = bar * 4
    rng = s.rng

    def stroke(kind, step, gain, pan=0, index=None, jitter=.008):
        if index is None:
            index = rng.integers(len(samples[kind]))
        time = start + step / 4 + rng.uniform(-jitter, jitter)
        s.hit(time, samples[kind][index], gain, pan, .027 if kind == 'kick' else .116)

    chase_kick = ((0, 6, 10), (0, 3, 7, 10), (0, 6, 9, 14), (0, 3, 8, 10))
    fury_kick = ((0, 3, 6, 10, 14), (0, 3, 8, 11), (0, 6, 8, 10, 14), (0, 2, 6, 9, 11))
    kicks = (fury_kick if heavy else chase_kick)[bar % 4]
    if break_bar:
        kicks = (0, 6) if bar % 2 == 0 else (0, 3, 10)
    for step in kicks:
        stroke('kick', step, .67 if step == 0 else .593, jitter=0)
        s.pump(start + step / 4)
    for step in ((8,) if break_bar else (4, 12)):
        stroke('snare', step, .474 if heavy else .45, -.04)
        stroke('rim', step + .045, .147, .22)
    for step in ((3, 11, 15) if bar % 2 else (7, 11)):
        if not break_bar:
            stroke('snare', step, .085, -.28, jitter=.022)
    for step in range(0, 16, 4 if break_bar else 2):
        open_hat = step == 6 or (step == 14 and bar % 4 in (1, 3))
        volume = (.069 if step % 4 else .041) * rng.uniform(.8, 1.13)
        stroke('hat' if open_hat else 'tick', step, volume, .31)
        if not break_bar and step % 4 == 2 and (bar % 4 in (1, 2) or heavy):
            stroke('tick', step + 1.067, .029, -.23)
    if bar % 8 == 7:
        for i, step in enumerate((9, 10, 11, 12, 13.5, 14, 15)):
            stroke('tom', step, .194 + i * .022, .47 - i * .15, 4 - i // 2)
    elif heavy or (8 <= bar < 16):
        for i, step in enumerate((0, 3, 6, 8, 11, 14)):
            gain = (.231 if i % 3 == 0 else .144) * (.78 if break_bar else 1)
            stroke('tom', step, gain, (-.35, .34)[i % 2], (bar + i) % 4)
    else:
        for step in ((3, 10, 15) if bar % 2 else (2, 7, 14)):
            stroke('rim', step, .103, -.37)


# Four different eight-bar harmonic arcs. Low notes are MIDI pitches.
CHASE = (
    (38, 38, 34, 36, 38, 41, 34, 33),
    (38, 38, 36, 36, 34, 34, 31, 33),
    (34, 36, 38, 41, 34, 36, 33, 33),
    (31, 34, 38, 36, 31, 34, 33, 33),
    (38, 38, 34, 36, 38, 41, 34, 33),
)
FURY = (
    (38, 39, 38, 36, 38, 34, 31, 33),
    (38, 38, 39, 36, 38, 31, 34, 33),
    (34, 31, 38, 38, 34, 39, 36, 33),
    (38, 39, 38, 39, 31, 34, 36, 33),
    (38, 39, 38, 36, 38, 34, 31, 33),
)

# Call and response. Each tuple holds the sixteenth-note position and MIDI note.
CHASE_HOOK = (
    ((0, 74), (3, 69), (6, 77), (10, 76), (12, 74)),
    ((2, 69), (6, 72), (8, 69), (11, 65), (14, 62)),
    ((0, 70), (3, 65), (6, 74), (10, 72), (14, 70)),
    ((2, 67), (6, 64), (8, 67), (14, 72), (15, 76)),
    ((0, 77), (6, 74), (8, 69), (11, 72), (14, 74)),
    ((0, 81), (3, 79), (7, 77), (10, 72), (14, 69)),
    ((0, 70), (4, 65), (6, 62), (11, 65), (14, 70)),
    ((0, 69), (3, 64), (6, 67), (10, 64), (12, 61)),
)
FURY_HOOK = (
    ((0, 62), (3, 74), (6, 75), (7, 74), (10, 69), (14, 62)),
    ((0, 63), (3, 70), (6, 75), (10, 79), (12, 75), (15, 74)),
    ((0, 74), (2, 69), (6, 65), (8, 62), (11, 69), (14, 74)),
    ((3, 72), (6, 67), (10, 72), (13, 75), (14, 72)),
    ((0, 74), (3, 77), (6, 81), (8, 77), (11, 74), (14, 69)),
    ((0, 70), (3, 77), (6, 74), (9, 70), (12, 65), (14, 62)),
    ((0, 67), (2, 70), (6, 74), (11, 70), (14, 67)),
    ((0, 69), (3, 73), (6, 76), (10, 73), (12, 69)),
)


def battle(heavy):
    """Run through a hook, a low response, a soaring bridge and a reprise."""
    s = Score('fury' if heavy else 'chase', 3141 if heavy else 2487)
    rng = s.rng
    samples = kit(rng, heavy)
    harmony = FURY if heavy else CHASE
    hook = FURY_HOOK if heavy else CHASE_HOOK
    for bar in range(s.bars):
        section, line = divmod(bar, 8)
        quiet = 24 <= bar < 28
        at = 4 * bar
        root = harmony[section][line]
        third = 3 if root in (31, 38) or (heavy and root == 36) else 4
        chord = (root + 12, root + 19, root + 24 + third)
        percussion(s, samples, bar, heavy, quiet)

        # Short rests in the bass preserve the contour of the footwork.
        if quiet:
            bass_line = ((0, 0, 6), (7, 7, 2), (10, 0, 5))
        elif heavy:
            bass_line = ((0, 0, 2.6), (3, 0, 2), (6, 12, 1.8),
                         (8, 0, 2.6), (11, 7, 2.2), (14, 0, 1.9))
        elif line % 2 == 0:
            bass_line = ((0, 0, 4.7), (6, 0, 2.1), (9, 12, 1.8), (12, 7, 3.1))
        else:
            bass_line = ((0, 0, 2.7), (3, 7, 3.8), (8, 0, 2), (10, 0, 4.65))
        for step, interval, length in bass_line:
            x = bass(root + interval, length * s.beat / 4, 1 if heavy else .48)
            s.at(at + step / 4, x, .318 if interval == 0 else .233)

        if section in (0, 4):
            for i, (step, note) in enumerate(hook[line]):
                offset = step / 4 + (.021 if step % 2 else 0)
                duration = .78 if i % 3 else 1.48
                s.pluck(at + offset, note, .404 if i == 0 else .341, -.22,
                        duration, -.073 if i == 0 else -.017)
                if section == 4 and i % 2 == 0:
                    s.pluck(at + offset + .029, note - 12, .207, .48, .77)
            if section == 4:
                s.at(at + .021, cloud(rng, chord, s.beat * 4.68), .069, .13, .18)
        elif section == 1:
            for i, step in enumerate((0, 3, 6, 8, 10, 13, 14)):
                interval = (12, 19, 24, 12, 19, 24 + third, 24)[i]
                s.pluck(at + step / 4, root + interval, .322, -.26, .62)
            if line % 2 == 0:
                s.at(at, bell(root + 36, 1.43, .56), .128, .43, .32, .33)
            else:
                s.at(at + .38, reed(rng, root + 31, s.beat * 2.45), .2, .28, .3, .29)
        else:
            # A broad breath line leaves the pulse exposed in bars 25–28.
            s.at(at - .26, cloud(rng, chord, s.beat * 5.16), .107, -.21, .25)
            s.at(at, bell(root + 24, 1.71, .58), .16, .33, .26, .22)
            pitches = (root + 36 + third, root + 31, root + 36)
            if section == 2:
                for pos, pitch, length in zip((0, 1.47, 2.44), pitches, (1.6, .92, 1.68)):
                    s.at(at + pos, reed(rng, pitch, length * s.beat), .197, .31, .26, .28)
            steps = (0, 6, 11) if quiet else (0, 3, 6, 8, 11, 14)
            for i, step in enumerate(steps):
                interval = (12, 19, 24 + third, 24, 19, 12)[i]
                s.pluck(at + step / 4, root + interval, .273, -.33, 1.11)

        if line == 0:
            s.at(at, bell(62, 2.85, .76), .22, .18, .33)
            t = clock(1.17)
            crash = noise(rng, t, 3840, 12_500) * np.exp(-4.35 * t)
            s.hit(at, trim(crash), .096, -.38, .22)
        if line == 7:
            t = clock(3.92 * s.beat)
            rise = noise(rng, t, 1250, 7200) * (t / t[-1]) ** 2.6
            s.at(at, trim(rise), .091, .36, .19)
        if 28 <= bar < 32:
            for step in range(0, 16, 1 if bar == 31 else 2):
                level = .046 + .13 * (bar - 28 + step / 16) / 4
                s.hit(at + step / 4, samples['snare'][step % 5], level, -.33)
    break_start = frames(s.beat * 24 * 4)
    break_length = frames(s.beat * 4 * 4)
    contour = 1 - .245 * trim(np.ones(break_length), .053, s.beat * 1.5)
    for bus in (s.pulse, s.music):
        bus[break_start:break_start + break_length] *= contour[:, None]
    return s.finish()

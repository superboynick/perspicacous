"""One-shots. Positive feedback uses D and A, danger uses falling rough dyads."""

import numpy as np
from scipy import signal

from dsp import (
    TAU, arc, bell, clock, curve, drop, drum, frames, noise, peak,
    pick, room, shape, stack, trim,
)


def master(rng, x, level, wet):
    """Calibrate the loudest 50 ms so a long tail doesn't inflate the transient."""
    if wet:
        reflection = signal.oaconvolve(x, room(rng, .34))
        x = np.pad(x, (0, frames(.105)))
        x += wet * reflection[:len(x)]
    x = shape(x, 36, 14_500)
    length = frames(.05)
    energy = np.cumsum(np.r_[0., x * x])
    amplitude = np.sqrt(np.max(energy[length:] - energy[:-length]) / length)
    x = np.tanh(x / amplitude * 10 ** (level / 20) / .72) * .72
    return trim(x, .0006, .024) * min(1, .64 / peak(x))


def cues():
    rng = np.random.default_rng(6199)
    out = {}

    def add(name, x, level, wet=.1):
        out[name] = master(rng, x, level, wet)

    def scrape(duration, lo, hi, fall=3.5, attack=.001):
        t = clock(duration)
        x = noise(rng, t, lo, hi) * np.exp(-fall * t / duration)
        return trim(x, attack, min(.03, duration * .28))

    def wind(duration, apex, lo=160, hi=3200):
        # Peak of the noise brightens as it passes by.
        t = clock(duration)
        envelope = curve(t, (0, 0), (apex, 1), (duration, 0)) ** 1.65
        x = noise(rng, t, lo, hi * .34)
        x += .52 * envelope * noise(rng, t, hi * .42, hi)
        return x * envelope

    def chips(n, duration, base):
        pieces = []
        for i in range(n):
            t = clock(rng.uniform(.025, .108))
            f = base * rng.uniform(.65, 1.61)
            x = np.sin(TAU * f * t) + .59 * np.sin(TAU * f * 1.49 * t)
            x += .45 * noise(rng, t, 3500, 9600)
            at = duration * rng.random() ** 1.5
            level = rng.uniform(.49, 1.16) * (1 - .71 * at / duration)
            pieces.append((at, level, trim(x * np.exp(-65 * t), .0004, .01)))
        return stack(duration + .1, *pieces)

    def rasp(duration, start, end):
        # Growl made from two moving resonant bands and an irregular glottal pulse.
        t = clock(duration)
        flutter = .3 * np.sin(TAU * 21.3 * t) + .17 * np.sin(TAU * 8.9 * t)
        p = arc(t, start, end, duration / 3.6) + flutter
        throat = np.tanh(4.1 * (np.sin(p) + .49 * np.sin(1.473 * p)))
        throat += .24 * noise(rng, t, 220, 3200)
        x = .74 * throat + shape(throat, 390, 610) + .86 * shape(throat, 890, 1460)
        return trim(x, .013, duration * .45)

    # Boot on roof tile: cloth, heel, toe, a few loose granules.
    for i, f in enumerate((168, 142, 157, 134), start=1):
        toe = rng.uniform(.023, .043)
        add(f'foot{i}', stack(.173,
            (0, .76, drum(rng, f, .106, .15)),
            (0, .31, scrape(.09, 650, 4700)),
            (toe, .35, drum(rng, f * 1.46, .135, .12)),
            (toe, .11, scrape(.12, 320, 3400)),
            (toe + .015, .047, chips(5, .047, 1840))),
            -18.6, .044)
    add('jump', stack(.307,
        (0, .7, drum(rng, 171, .142)),
        (0, .36, scrape(.17, 320, 5100)),
        (.016, .44, wind(.284, .063, 240, 3400)),
        (.012, .25, drop(194, 429, .195, .077))), -17)
    add('land', stack(.36,
        (0, .8, drum(rng, 90, .295)),
        (.008, .56, drop(187, 57, .31)),
        (0, .41, scrape(.179, 280, 5200)),
        (.045, .24, drum(rng, 176, .16)),
        (.082, .13, chips(8, .127, 1583))), -13.9)
    t = clock(.56)
    granular = np.abs(noise(rng, t, 9, 57)) * noise(rng, t, 370, 5800)
    add('slide', stack(.58,
        (0, .57, drum(rng, 129, .19)),
        (0, .27, trim(granular, .016, .2) * np.exp(-3.4 * t)),
        (0, .52, wind(.574, .054, 137, 2130)),
        (.004, .25, scrape(.46, 90, 420, 1.7))), -16.7, .053)
    add('dash', stack(.357,
        (0, .82, drop(390, 61, .28)),
        (0, .48, wind(.305, .034, 118, 5600)),
        (.022, .25, wind(.323, .078, 272, 3140)),
        (.006, .34, drop(1422, 270, .222, .051)),
        (0, .31, scrape(.102, 2600, 7100))), -13.5)
    t = clock(.25)
    cable = np.sin(arc(t, 125, 34, .087)) ** 8 * noise(rng, t, 2200, 4900)
    add('grapple', stack(.343,
        (0, .47, drum(rng, 311, .129, .6)),
        (.008, .55, drop(2710, 387, .243, .051)),
        (.016, .38, trim(cable)),
        (0, .5, wind(.281, .05, 430, 5200)),
        (.121, .32, bell(83, .193))), -15)

    # Hero weapon: a hard transient over a spring snap and a low pressure wave.
    add('fire', stack(.315,
        (0, .87, scrape(.087, 1150, 9700, 5.4)),
        (0, .86, drop(830, 98, .142, .009)),
        (.004, 1.1, drum(rng, 104, .26, .62)),
        (.009, .42, scrape(.23, 310, 1800)),
        (.018, .42, drop(2142, 439, .136, .026)),
        (.041, .31, drum(rng, 394, .115)),
        (.055, .18, chips(5, .051, 2328))), -12.8, .145)
    add('hit', stack(.119,
        (0, .84, drum(rng, 243, .104, .41)),
        (0, .57, scrape(.078, 1000, 7800)),
        (.021, .39, pick(rng, 86, .095, .07)),
        (.014, .27, scrape(.071, 200, 3300))), -16, .06)
    add('shatter', stack(.41,
        (0, .77, scrape(.167, 900, 9000)),
        (0, .68, drum(rng, 151, .16, .6)),
        (.01, .51, chips(27, .256, 2530)),
        (.011, .31, drop(530, 114, .285)),
        (.073, .23, scrape(.292, 2900, 7700))), -15.7, .136)
    add('seal', stack(.666,
        (0, .69, drum(rng, 367, .111)),
        (0, .7, bell(81, .414)),
        (.068, .86, bell(86, .582)),
        (.027, .19, chips(8, .19, 2810)),
        (.025, .22, wind(.184, .072, 750, 7200))), -15.6, .19)

    add('hurt', stack(.361,
        (0, .92, drum(rng, 96, .243, .47)),
        (.01, .62, scrape(.196, 380, 4200)),
        (0, .63, drop(530, 83, .225, .05)),
        (.028, .66, rasp(.294, 224, 82)),
        (.06, .36, drop(673, 190, .287, .084))), -13.2)
    add('hunt', stack(.82,
        (0, .63, rasp(.456, 89, 136)),
        (.021, .66, drum(rng, 72, .347)),
        (.15, .57, bell(68, .615, .33)),
        (.178, .31, bell(67, .489, .41)),
        (.23, .68, drum(rng, 62, .38)),
        (.26, .37, rasp(.519, 143, 55))), -15.5, .202)
    add('strike', stack(.44,
        (0, .62, rasp(.352, 155, 72)),
        (0, .63, wind(.31, .083, 152, 4700)),
        (.031, .36, drop(1435, 121, .22, .056)),
        (.088, .86, drum(rng, 99, .312)),
        (.093, .59, scrape(.156, 520, 7800))), -13.4)
    add('death', stack(1.42,
        (0, .61, drum(rng, 65, .85)),
        (0, .67, scrape(.265, 270, 4500)),
        (.026, .68, drop(202, 37, .943, .174)),
        (.06, .33, rasp(.627, 127, 48)),
        (.013, .51, bell(57, 1.2)),
        (.208, .69, bell(51, 1.207, .35))), -14, .241)
    add('demon', stack(1.175,
        (0, .91, drum(rng, 67, .57)),
        (0, .55, wind(.581, .141, 216, 4500)),
        (.022, .66, rasp(.788, 72, 143)),
        (.055, .58, drop(117, 588, .581, .153)),
        (.153, .97, drum(rng, 73, .81)),
        (.156, .62, bell(62, .965)),
        (.181, .47, chips(18, .443, 2060)),
        (.218, .43, rasp(.835, 117, 42))), -13.1, .22)

    def flourish(notes, spacing, length):
        return [(i * spacing, .77, bell(note, length, .63))
                for i, note in enumerate(notes)]

    add('exit', stack(1.25,
        (0, .76, drum(rng, 97, .365)),
        (0, .28, wind(.538, .132, 345, 4700)),
        *flourish((69, 74, 81), .103, 1.02)), -15.4, .24)
    add('win', stack(2.05,
        (0, 1, drum(rng, 73, .672)),
        (0, .52, chips(13, .37, 2530)),
        (.286, .82, drum(rng, 109, .48)),
        (.424, .91, drum(rng, 73, .94)),
        (.424, .64, bell(62, 1.6)),
        *flourish((62, 69, 74, 77, 81), .106, 1.36)), -14.1, .25)
    add('ui', stack(.099,
        (0, .57, drum(rng, 628, .068, .22)),
        (.004, .6, pick(rng, 81, .087))), -21.2, .025)
    add('confirm', stack(.251,
        (0, .71, pick(rng, 69, .165)),
        (0, .52, drum(rng, 288, .12)),
        (.059, .77, pick(rng, 74, .183))), -17.7)
    add('restart', stack(.21,
        (0, .64, wind(.177, .068, 380, 5400)),
        (0, .69, drop(329, 922, .146, .049)),
        (.071, .79, drum(rng, 193, .123))),
        -16.8, .064)
    add('bell', stack(2.71,
        (0, .68, drum(rng, 148, .37, .24)),
        (0, 1.01, bell(57, 2.68, .79)),
        (.018, .14, scrape(.581, 290, 5200))), -16, .31)
    add('ready', stack(.226,
        (0, .55, drum(rng, 294, .133)),
        (.002, .85, bell(74, .218))), -17.8, .096)
    add('boost', stack(.421,
        (0, .7, drop(101, 384, .303, .073)),
        (0, .41, wind(.344, .037, 260, 4400)),
        (0, .54, drum(rng, 142, .225)),
        (.039, .64, pick(rng, 74, .344, -.18))), -15)
    add('parry', stack(.4,
        (0, .54, drum(rng, 191, .2)),
        (0, .73, scrape(.099, 1700, 8900)),
        (.009, .6, bell(86, .386, 1.13)),
        (.018, .46, chips(11, .218, 2880))), -16)
    # The wall is a dull thunk. A valid hit has a brighter, shorter click.
    add('impact', stack(.161,
        (0, .67, drum(rng, 178, .129, .13)),
        (.005, .29, scrape(.121, 290, 2800)),
        (.028, .14, chips(4, .045, 1210))), -19.8, .054)
    add('charged', stack(.544,
        (0, .49, wind(.26, .133, 540, 4200)),
        (0, .86, pick(rng, 57, .222)),
        (.043, .76, pick(rng, 62, .241)),
        (.092, .7, pick(rng, 65, .262)),
        (.151, .65, bell(69, .384, .56))), -16.3, .158)
    add('locked', stack(.288,
        (0, .79, drum(rng, 198, .134, .25)),
        (.016, .41, drop(275, 173, .097)),
        (.112, .72, drum(rng, 152, .151, .25)),
        (.124, .46, drop(214, 127, .149))), -17.3, .091)
    return out

"""WHITEOUT and BREAKLINE cue banks, keyed to the simulation's event names."""

import numpy as np

from cues import master
from dsp import TAU, arc, clock, curve, drop, drum, hz, noise, stack, trim


SNOW = (
    'foot1 foot2 foot3 foot4 jump land slide dash charged grapple boost '
    'fire fire0 fire2 fire3 hit impact break parry hunt strike hurt death exit win locked'
).split()
PORT = (
    'foot1 foot2 foot3 foot4 jump land slide dash grapple parry boost seal win locked hurt hunt'
).split()


def plate(frequency, seconds, bright=.65):
    """Inharmonic modes shared by drone shells, rail contacts and dock plates."""
    t = clock(seconds)
    x = np.zeros_like(t)
    for ratio, amplitude in ((1, 1), (1.536, .52), (2.427, .43), (3.216, .32),
                             (5.477, .23), (7.163, .21), (9.31, .14), (12.98, .085)):
        if ratio * frequency > 14_000:
            continue
        decay = np.exp(-(3 + .61 * ratio) * t / seconds)
        x += amplitude * (1 if ratio < 2 else bright) * decay * np.sin(TAU * frequency * ratio * t)
    return trim(x, .00042, .018)


def chime(note, seconds, index=.84):
    """A short FM tone. The sidebands soften quickly after the attack."""
    t = clock(seconds)
    p = TAU * hz(note) * t
    wave = np.sin(p + index * np.exp(-14 * t) * np.sin(2.01 * p))
    wave += .33 * np.sin(2.004 * p) * np.exp(-5 * t)
    return trim(wave * np.exp(-3.6 * t / seconds), .0023, .041)


def servo(start, end, seconds, flutter=42):
    t = clock(seconds)
    p = arc(t, start, end, seconds * .32)
    level = .73 + .27 * np.sin(arc(t, flutter * 1.3, flutter, .066))
    x = np.sin(p + .82 * np.sin(2.23 * p)) + .48 * np.sin(1.994 * p + .36)
    return trim(np.tanh(1.27 * x) * level, .002, seconds * .54)


def bank(prefix, seed):
    """Give each sport its own random stream and common synthesis shortcuts."""
    rng = np.random.default_rng(seed)
    out = {}

    def add(name, d, level, *layers, wet=.06):
        out[prefix + '_' + name] = master(rng, stack(d, *layers), level, wet)

    def air(d, lo, hi, at=.003):
        t = clock(d)
        x = noise(rng, t, lo, hi)
        env = curve(t, (0, 0), (at, 1), (d, 0)) ** 2.46
        return x * env

    return rng, out, add, air


def whiteout():
    rng, out, add, air = bank('snow', 28561)

    def powder(d):
        # Compressed snow first crunches in clumps, then releases a soft hiss.
        t = clock(d)
        grains = np.clip(noise(rng, t, 22, 146) + .07, 0, 2.6)
        crunch = noise(rng, t, 430, 2600) * (.31 + grains)
        crystals = noise(rng, t, 1950, 7850) * rng.random(len(t)) ** 4
        pressure = curve(t, (0, 0), (.013, 1), (.042, .47), (.068, .71), (d, 0))
        return trim((crunch + .95 * crystals) * pressure, .003, .028)

    for i, f in enumerate((114, 134, 119, 107), start=1):
        add(f'foot{i}', .194, -19.9,
            (0, .79, drum(rng, f, .127, .067)),
            (.004, .47, powder(rng.uniform(.156, .19))),
            (.041, .23, air(.13, 110, 590, .021)), wet=.022)
    add('jump', .31, -17.4,
        (0, .64, powder(.149)), (0, .94, drop(167, 79, .133)),
        (.013, .44, air(.278, 180, 2260, .069)), (.021, .32, servo(186, 364, .169)))
    add('land', .359, -14.2,
        (0, .72, drop(316, 61, .289, .019)), (0, .94, drum(rng, 84, .342, .136)),
        (.008, .526, powder(.224)), (.058, .22, air(.26, 680, 3910, .017)))
    add('slide', .64, -17.3,
        (0, .54, powder(.222)), (0, .67, air(.625, 240, 2150, .066)),
        (.013, .76, drop(221, 71, .428, .076)), (.055, .31, air(.512, 2300, 7200, .087)))
    add('dash', .382, -14.5,
        (0, .67, servo(530, 96, .276, 106)), (.001, .71, air(.324, 184, 2400, .021)),
        (.01, .29, air(.35, 2850, 8100, .044)), (0, .66, drop(446, 51, .296)))
    # Tree catch: a dry hand slap, bark creak, the release of bent branches.
    add('charged', .44, -15.1,
        (0, .71, drum(rng, 271, .133, .21)), (0, .54, air(.16, 720, 4850)),
        (.029, .52, plate(205, .176, .17)), (.035, .42, servo(151, 491, .194, 17)),
        (.052, .48, air(.375, 160, 2860, .057)), (.089, .17, powder(.265)))
    # Throw/recall and catch have opposite pitch contours and onset shapes.
    add('grapple', .337, -15.6,
        (0, .59, plate(478, .144)), (.008, .46, servo(1220, 206, .257, 32)),
        (.003, .54, air(.287, 280, 5080, .039)), (.029, .49, drop(327, 74, .266)))
    add('boost', .226, -15.3,
        (0, .35, servo(250, 980, .119, 98)), (.003, .28, air(.132, 1800, 8100, .022)),
        (.015, .74, drum(rng, 125, .187)), (.022, .72, plate(631, .117)),
        (.051, .62, plate(386, .141)), (.071, .35, chime(78, .15)))

    # Pulse, glove, fan and arc all share the hand switch. Each discharges
    # differently, including the wide tool's three short, overlapping transients.
    switch = (0, .5, plate(381, .083, .73))
    add('fire', .269, -13.7, switch,
        (0, 1, drop(1127, 84, .15, .009)), (0, .73, air(.11, 650, 6930)),
        (.003, .8, drum(rng, 109, .237, .33)), (.012, .53, servo(1750, 409, .12, 74)),
        (.041, .21, air(.19, 1660, 4630)))
    add('fire0', .191, -14.2, switch,
        (0, .81, drum(rng, 121, .17)), (.003, .71, servo(470, 125, .156, 44)),
        (.006, .66, air(.17, 210, 3130, .021)))
    add('fire2', .319, -13.6, switch,
        (0, 1.07, drum(rng, 96, .3)), (.003, .87, air(.174, 940, 7900)),
        (.008, .97, drop(620, 66, .245, .021)), (.022, .78, plate(724, .134)),
        (.041, .62, plate(577, .161)), (.048, .68, air(.256, 272, 2970)))
    add('fire3', .317, -13.9, switch,
        (0, .82, drop(969, 76, .266, .013)), (0, .78, air(.122, 1100, 6700)),
        (.011, .79, servo(841, 283, .168, 132)), (.033, .38, servo(1771, 714, .121, 79)),
        (.056, .57, air(.211, 420, 3340)), (.102, .42, drop(1465, 159, .184, .041)))
    add('impact', .145, -20,
        (0, .46, powder(.134)), (0, .79, drum(rng, 171, .108, .102)), wet=.03)
    add('hit', .141, -17,
        (0, .82, plate(571, .117)), (0, .56, air(.12, 1200, 7800)),
        (.008, .58, drop(950, 161, .128, .019)))
    # Rotor failure: high-speed deceleration and a staggered shower of fragments.
    debris = [(rng.uniform(.012, .24), rng.uniform(.091, .29),
               plate(rng.uniform(470, 2210), rng.uniform(.044, .152))) for _ in range(15)]
    add('break', .447, -15.8,
        (0, .66, air(.19, 850, 6300)), (0, .93, drum(rng, 106, .221, .32)),
        (.012, .54, servo(423, 42, .311, 38)), (.029, .46, plate(375, .195)), *debris, wet=.114)
    add('parry', .302, -16.1,
        (0, .96, plate(401, .152)), (0, .78, air(.102, 1400, 7900)),
        (.01, .79, drop(496, 79, .256)), (.034, .45, chime(78, .215)))
    add('hunt', .421, -18.1,
        (0, .44, air(.219, 460, 3520)), (0, .8, chime(76, .181)),
        (.137, .83, chime(75, .201)), (.19, .37, servo(353, 223, .212)))
    add('strike', .243, -16.3,
        (0, .6, servo(428, 890, .097, 128)), (.026, .68, air(.181, 990, 6280)),
        (.031, .78, drop(465, 91, .186)), (.049, .51, plate(841, .166)))
    add('hurt', .383, -14.2,
        (0, .74, drum(rng, 149, .24)), (0, .54, air(.186, 188, 4940)),
        (.014, .67, servo(616, 91, .281)), (.028, .66, drop(241, 63, .32)))
    add('death', 1.176, -15.3,
        (0, 1.07, drum(rng, 72, .716)), (0, .6, air(.312, 350, 5410)),
        (.031, .84, servo(481, 54, .728, 17)), (.027, .52, drop(137, 38, 1.06, .212)),
        (.09, .57, chime(69, .488)), (.31, .58, chime(60, .765)), wet=.149)
    add('locked', .282, -18.5,
        (0, .61, plate(278, .095)), (0, .66, chime(60, .129)),
        (.11, .64, chime(55, .144)))
    add('exit', .91, -15.9,
        (0, .59, plate(334, .173)), (0, .79, chime(66, .438)),
        (.112, .74, chime(73, .58)), (.229, .69, chime(78, .652)),
        (.064, .29, air(.553, 231, 3420, .124)), wet=.205)
    add('win', 1.742, -15,
        (0, .86, drum(rng, 92, .48)), (.033, .46, air(.573, 460, 6100, .063)),
        (.324, .88, plate(185, .717, .34)),
        *((i * .109, .74, chime(note, 1.2)) for i, note in enumerate((54, 61, 69, 73, 78))),
        wet=.257)
    return out


def breakline():
    rng, out, add, air = bank('port', 8648)

    def tread(f):
        # Rubber on painted steel over a hollow dock cavity.
        return stack(.15,
            (0, .81, drum(rng, f, .127, .27)), (0, .46, air(.079, 340, 4300)),
            (.007, .49, plate(f * 1.65, .135, .29)), (.028, .19, air(.106, 310, 2180)))

    for i, f in enumerate((145, 159, 132, 157), start=1):
        add(f'foot{i}', .172, -19.8, (0, .73, tread(f)),
            (.033, .21, plate(f * 2.21, .101, .27)), wet=.042)
    add('jump', .26, -17.3,
        (0, .83, tread(165)), (.007, .54, air(.246, 240, 3250, .048)),
        (.027, .41, drop(241, 418, .162, .048)))
    add('land', .296, -15.2,
        (0, .82, tread(134)), (.011, .85, drop(265, 67, .22, .018)),
        (.045, .34, plate(197, .226, .36)), (.062, .19, air(.151, 190, 1870)))
    add('slide', .542, -17.6,
        (0, .68, tread(158)), (.011, .58, air(.511, 240, 3220, .057)),
        (.028, .19, air(.371, 2800, 6100, .044)), (.014, .46, drop(247, 127, .372, .071)))
    add('dash', .36, -14.7,
        (0, .78, drop(452, 78, .328, .028)), (0, .47, air(.34, 180, 4780, .032)),
        (.012, .38, servo(300, 540, .143, 34)), (.043, .27, air(.29, 470, 2640, .068)))
    t = clock(.534)
    wheels = noise(rng, t, 390, 3870) * (.37 + np.sin(arc(t, 28, 52, .142)) ** 8)
    add('grapple', .586, -16.1,
        (0, .84, plate(463, .207)), (0, .56, tread(138)),
        (.016, .52, trim(wheels, .008, .19)), (.025, .3, servo(271, 398, .409, 50)),
        (.131, .21, plate(1042, .171)), (.244, .19, plate(985, .188)))
    add('parry', .261, -15.2,
        (0, .87, tread(162)), (.008, .54, air(.186, 670, 4400)),
        (.019, .35, drop(1147, 357, .093, .042)), (.027, .58, plate(208, .201, .48)))
    add('boost', .489, -15,
        (0, .94, drop(315, 77, .231)), (0, .56, air(.438, 195, 3170, .053)),
        (.021, .49, servo(178, 505, .28)), (.044, .31, air(.398, 2560, 6950, .099)),
        (.066, .42, chime(71, .394, .45)))
    add('seal', .468, -16.6,
        (0, .51, air(.164, 700, 6550, .017)), (.003, .73, chime(76, .314, .37)),
        (.063, .83, chime(83, .388, .42)), (.022, .54, drop(409, 134, .116)))
    add('hunt', .38, -18.4,
        (0, .78, chime(69, .151)), (.092, .71, chime(68, .218)),
        (.029, .34, air(.286, 550, 3300, .095)))
    add('hurt', .686, -16.4,
        (0, .63, drop(367, 58, .398, .117)), (0, .51, air(.472, 295, 2460, .057)),
        (.097, .54, drum(rng, 96, .277)), (.132, .49, air(.534, 380, 4750, .112)),
        *((.157 + .028 * i, .17, drop(220 + i * 44, 680 + i * 61, .067))
          for i in range(7)))
    add('locked', .29, -17.6,
        (0, .58, air(.235, 360, 4900, .127)), (0, .69, drop(792, 206, .19, .054)),
        (.141, .71, chime(64, .142)))
    add('win', 1.488, -15,
        (0, .72, tread(174)), (.018, .47, air(.568, 630, 5300, .09)),
        (.317, .79, drum(rng, 83, .668, .24)), (.336, .48, chime(59, .909)),
        *((i * .079, .69, chime(note, 1, .44)) for i, note in enumerate((64, 68, 71, 76, 83))),
        wet=.194)
    return out

"""Five original cues for the CUTLINE lobby, alpine rescue and harbor races."""

from banks import plate
from studio import Studio, finger, horn, ice, keys, polar, pulse, rotor, wood


def cutline():
    """Three Windows. Electric piano and muted bass in an unhurried shuffle."""
    s = Studio('cutline', 8342, 52, .36)
    # Each chord is paired with its own bass note. The bridge changes the
    # inversion under the returning five-note figure.
    chords = (
        (37, (52, 59, 63, 68)), (33, (52, 56, 61, 71)),
        (40, (52, 56, 61, 66)), (35, (51, 57, 61, 66)),
        (30, (52, 57, 61, 68)), (32, (51, 54, 59, 68)),
        (33, (52, 56, 61, 69)), (35, (52, 57, 61, 66)),
    )
    form = (0, 1, 2, 3, 0, 1, 4, 7, 4, 5, 6, 7, 4, 6, 0, 3, 0, 1, 2, 3, 4, 5, 6, 7)
    tune = (
        ((0, 76, 5), (6, 71, 2), (9, 75, 3), (12, 73, 3)),
        ((0, 68, 8), (10, 69, 1), (11, 71, 2), (14, 76, 3)),
        ((2, 78, 5), (8, 76, 3), (12, 73, 4)),
        ((1, 71, 5), (7, 66, 3), (12, 63, 2), (14, 66, 2)),
        ((0, 69, 6), (7, 68, 2), (10, 66, 3), (14, 69, 2)),
        ((0, 71, 5), (6, 68, 3), (10, 75, 4)),
        ((0, 76, 4), (5, 73, 3), (9, 71, 4), (13, 69, 3)),
        ((2, 66, 6), (9, 64, 5)),
    )
    for bar, index in enumerate(form):
        s.bar(bar, .042)
        root, chord = chords[index]
        if bar % 8 == 0:
            s.wind(2, .037)
            s.play(0, ice(76, 3.81), .088, .46, .43, .36)
        if bar < 8 or bar >= 16:
            s.stroke('k', (0, 7, 10) if bar % 2 == 0 else (0, 6, 11), .395, wet=.021)
            s.stroke('r', (4, 12), .137, -.24, .189)
            s.stroke('c', (4, 12), .193, .23)
            s.stroke('h', (2, 6, 10, 14), .048, .39)
            s.stroke('h', (3, 7, 15), .023, -.38)
        else:
            s.stroke('k', (0, 11), .311)
            s.stroke('s', (8,), .194, -.12)
            s.stroke('r', (3, 7, 12, 15), .092, .38)
        # Rolled chords followed by two short, syncopated comping notes.
        for i, note in enumerate(chord):
            s.at(s.start + .021 * i, keys(note, 1.93), .109, -.58 + .21 * i, .29, .093)
            if i in (1, 2):
                s.play(7, keys(note, .371, .44), .071, -.17, .232)
                s.play(11, keys(note, .423, .52), .08, .23, .196)
        for step, interval, length in ((0, 0, 5.3), (6, 7, 2), (10, 12, 2.7), (14, 7, 1.6)):
            s.play(step, finger(root + interval, s.beat * length / 4, .23), .302, space=.028)
        for step, note, length in tune[index]:
            d = s.beat * length / 4
            if 8 <= bar < 16:
                s.play(step, horn(note - 12, d, -.14, .003, .26), .159, .28, .276, .19)
            else:
                s.play(step, keys(note, d + .216), .172, .24, .234, .241)
                if bar >= 16 and length > 3:
                    s.play(step, ice(note + 12, d + .14), .069, -.27, .417, .169)
        if bar >= 16:
            s.at(s.start - .25, polar(chord[1], 2.84), .134, .44, .31)
    return s.finish(tail=2.36, tap_beats=.72, drive=.84)


def snowfall():
    """Isobar. Half-time drums against groups of three high ice strikes."""
    s = Studio('snowfall', 3672, 48, .248)
    s.atmosphere(.035)
    # F# minor. The major seventh on D, followed by a C# pedal, hangs unresolved.
    chords = (
        (30, (49, 57, 64)), (38, (50, 57, 61)), (35, (54, 57, 62)),
        (37, (49, 56, 61)), (33, (52, 59, 61)), (40, (52, 59, 66)),
    )
    form = (
        0, 0, 1, 3, 0, 0, 1, 2, 0, 4, 1, 3, 2, 2, 1, 5, 0, 3, 1, 3,
        1, 2, 4, 3, 0, 3, 0, 2, 1, 3, 4, 5, 0, 2, 1, 3,
    )
    spark = (
        (78, 73, 81, 80, 76), (78, 74, 73, 69, 73), (71, 78, 74, 71, 69),
        (73, 68, 73, 75, 68), (76, 73, 69, 76, 71), (76, 71, 78, 76, 68),
    )
    for bar, index in enumerate(form):
        s.bar(bar)
        root, chord = chords[index]
        opening = bar < 4
        silence = 20 <= bar < 24
        if bar in (4, 12, 24, 32):
            s.wind(3.73, .077)
            s.wind(1.77, .057, False, -.23)
        if not silence:
            kicks = ((0, 6, 11), (0, 3, 10, 14), (0, 7, 11), (0, 5, 10))[bar % 4]
            s.stroke('k', (0, 6) if opening else kicks, .576, wet=.024)
            s.stroke('s', (8,), .431, -.07, .241)
            s.stroke('c', (8,), .189, .22, .32)
            s.stroke('h', (2, 5, 7, 11, 14), .047, -.44)
            s.stroke('r', (3, 6, 12, 15), .084, .38, .211)
            if bar >= 12:
                s.stroke('o', (6, 14), .053, .24)
                s.stroke('s', (7, 13), .077, -.36)
            if bar % 8 == 3 and not opening:
                s.stroke('t', (10, 12, 13.5, 15), .279, -.19, .142)
        else:
            s.stroke('r', (0, 3, 6, 9, 12), .089, .43, .46)
            s.stroke('t', (0, 8), .273, -.23, .32)
        for i, note in enumerate(chord):
            s.at(s.start - .26, polar(note, 2.47, -.024 + i * .029),
                 .139 if not silence else .202, -.53 + i * .52, .342)
        if silence:
            s.play(0, rotor(root, 1.48), .177, space=.081)
        else:
            notes = ((0, 0, 5.2), (6, 0, 1.8), (10, 7, 2.8), (14, 12, 1.57))
            for step, interval, length in notes:
                x = rotor(root + interval, length * s.beat / 4, slide=.4 if step == 0 else 0)
                s.play(step, x, .329 if interval == 0 else .216, space=.012)
        for i, (step, note) in enumerate(zip((0, 3, 6, 9, 14), spark[index])):
            if opening and i % 2 or silence and i > 2:
                continue
            gain = (.168, .093, .147, .102, .112)[i]
            s.play(step, ice(note, .633), gain, -.47 if i % 2 else .41, .339, .357)
        if 12 <= bar < 20 or bar >= 28:
            s.play(0, horn(chord[1], .826, -.43, .007, .24), .201, -.18, .286)
            s.play(7, horn(chord[2], .791, .17, .008, .3), .164, .2, .249)
        if bar % 4 == 3:
            s.play(12, plate(455, .553, .28), .088, .46, .415, .196)
    s.breakdown(20, 4, .285)
    return s.finish(tail=2.83, tap_beats=1.25, drive=.855, pre_roll=.014)


def avalanche():
    """Rotor Nine. Split breaks, syncopated sub slides, siren-like brass."""
    s = Studio('avalanche', 7395, 52, .95)
    s.atmosphere(.019)
    # Three answers to the same downward call. The first and last answers sit
    # on an F# pedal, but their snare fills point into different downbeats.
    roots = (
        (30, 30, 31, 37, 30, 30, 38, 37), (30, 33, 35, 37, 30, 30, 31, 37),
        (38, 40, 30, 30, 38, 35, 37, 37), (30, 30, 31, 30, 38, 37, 35, 37),
        (30, 31, 30, 37, 30, 33, 38, 37), (30, 30, 31, 37, 38, 35, 37, 37),
    )
    calls = ((0, 24, 4.7), (6, 19, 1.7), (9, 12, 1.8), (12, 19, 3.7))
    answers = ((0, 24, 6), (7, 12, 2), (10, 19, 3.5), (14, 24, 1.8))
    for bar in range(s.bars):
        s.bar(bar)
        section, line = divmod(bar, 8)
        root = roots[section][line]
        half = 24 <= bar < 28
        if line == 0:
            s.wind(2.87, .076)
            s.wind(2.19, .107, False, -.41)
            s.play(0, plate(261, .85, .57), .148, -.45, .232)
        if half:
            s.stroke('k', (0, 6), .493)
            s.stroke('s', (8,), .368, -.29, .319)
            s.stroke('t', (3, 6, 10, 14), .191, .31, .159)
        else:
            kicks = ((0, 7, 10), (0, 3, 10), (0, 6, 9, 14), (0, 3, 7, 10))[line % 4]
            s.stroke('k', kicks, .631, wet=.024)
            s.stroke('s', (4, 12), .511, -.06)
            s.stroke('c', (4, 12), .215, .33)
            s.stroke('s', (3, 7, 11, 15) if line % 2 else (6, 9, 15), .107, -.32)
            s.stroke('h', range(0, 16, 2), .059, .28)
            s.stroke('o', (6, 14), .041, -.47)
            if line == 7:
                s.stroke('t', (9, 10, 11, 14, 15), .211, .38)
            if section in (1, 4):
                s.stroke('r', (1, 3, 7, 10, 13, 15), .087, -.42)
        lows = ((0, 0, 5.7), (7, 12, 2), (10, 0, 1.8), (12, 7, 3.1))
        if line % 2:
            lows = ((0, 0, 2.9), (3, 0, 2.8), (6, 7, 3.7), (10, 0, 5.4))
        if half:
            lows = ((0, 0, 10), (12, 7, 3.6))
        for step, interval, length in lows:
            x = rotor(root + interval, s.beat * length / 4, not half, 2.7 if step == 10 else 0)
            s.play(step, x, .336 if interval == 0 else .223, space=.018)
        if section in (0, 1, 4, 5):
            for step, interval, length in (calls if line % 2 == 0 else answers):
                x = horn(root + interval, length * s.beat / 4, -1.24 if step == 0 else .25, .009, 1)
                s.play(step, x, .25, -.22, .191, .142)
                if section == 5:
                    s.play(step, pulse(root + interval + 12, .129), .117, .45, .123)
            for step in ((2, 3, 11) if line % 2 == 0 else (6, 13, 14)):
                s.play(step, ice(root + 43, .168), .127, .48, .268, .329)
        else:
            s.at(s.start - .37, polar(root + 24, 1.92), .201, -.49, .44)
            s.at(s.start - .19, polar(root + 31, 1.81, .027), .206, .49, .431)
            for i, step in enumerate((0, 3, 6, 10, 14)):
                note = root + (36, 31, 43, 36, 31)[i]
                s.play(step, ice(note, .46), .178, .29 * (-1) ** i, .31, .249)
        if 28 <= bar < 32:
            s.stroke('s', range(1, 16, 2 if bar < 31 else 1), .119 + .018 * (bar - 28), -.28)
    s.breakdown(24, 4, .276)
    return s.finish(tail=1.52, tap_beats=.493, drive=.986)


def wake():
    """Foam Trail. Swung dockside house with a wooden lead and wide chord chops."""
    s = Studio('wake', 3458, 55, .54)
    # The bass moves down a step even when the upper chord holds its shape.
    chords = (
        (40, (56, 59, 63, 66)), (39, (54, 59, 63, 66)),
        (37, (52, 56, 59, 64)), (33, (52, 56, 61, 71)),
        (30, (52, 57, 61, 68)), (35, (51, 57, 61, 66)),
        (32, (54, 59, 63, 68)), (33, (52, 59, 61, 64)),
    )
    form = (
        0, 1, 2, 3, 4, 6, 7, 5, 0, 1, 2, 3, 4, 6, 7, 5,
        2, 6, 3, 0, 4, 6, 7, 5, 0, 1, 2, 3, 4, 6, 7, 5,
    )
    hook = (
        (76, 71, 75, 76, 80), (78, 75, 71, 66, 71),
        (73, 68, 71, 76, 73), (69, 73, 71, 68, 64),
        (66, 69, 76, 73, 69), (71, 66, 69, 75, 71),
        (68, 75, 71, 68, 66), (69, 64, 71, 73, 76),
    )
    for bar, index in enumerate(form):
        s.bar(bar, .035)
        root, chord = chords[index]
        break_bar = 16 <= bar < 20
        if bar % 8 == 0:
            s.wind(3.74, .066)
            s.wind(2.42, .079, False, -.46)
        s.stroke('k', (0, 10) if break_bar else (0, 4, 8, 12), .597, wet=.022)
        if not break_bar:
            s.stroke('c', (4, 12), .397, .11, .149)
            s.stroke('s', (4, 12), .183, -.21)
            s.stroke('o', (2, 6, 10, 14), .078, .27)
            s.stroke('h', (1, 3, 7, 9, 13, 15), .035, -.38)
        else:
            s.stroke('r', (4, 12), .174, -.29, .21)
            s.stroke('h', (2, 6, 10, 14), .053, .45)
        s.stroke('r', (3, 6, 11, 14), .091, -.41, .118)
        if bar % 8 == 7:
            s.stroke('s', (10, 11, 13, 14, 15), .156, .22)
        bass_line = ((0, 0, 2), (2, 12, 1.8), (6, 0, 2.8), (10, 7, 2), (13, 0, 2.77))
        if bar % 2:
            bass_line = ((0, 0, 3.5), (5, 7, 1.64), (7, 12, 1.67), (10, 0, 3.7), (14, 7, 1.8))
        if break_bar:
            bass_line = ((0, 0, 6.2), (8, 7, 5.6))
        for step, interval, length in bass_line:
            s.play(step, finger(root + interval, length * s.beat / 4, .79), .394, space=.026)
        # The backbeat chord has both a soft electric key and a clipped reed edge.
        for i, note in enumerate(chord):
            pan = -.61 + .38 * i
            if break_bar:
                s.play(0, keys(note, 1.95), .129, pan, .316, .26)
            else:
                for step in (2, 6, 11, 14):
                    s.play(step, keys(note, .193), .086, pan, .153)
                if 8 <= bar < 16 or bar >= 24:
                    s.play(2, horn(note, .216, -.56, .006, .47), .081, -pan, .194)
                    s.play(10, horn(note, .182, .31, .005, .37), .073, -pan, .216)
        for i, (step, note) in enumerate(zip((0, 3, 7, 10, 13), hook[index])):
            lvl = .277 if i in (0, 3) else .227
            s.play(step, wood(note, .492), lvl, .32, .162, .331)
            if bar >= 24 and i % 2 == 0:
                s.play(step, pulse(note - 12, .233, .23), .116, -.31, .185, .171)
        if break_bar or 8 <= bar < 16:
            s.play(0, horn(chord[2], .668, -.83, .004, .61), .161, -.34, .245, .197)
            s.play(7, horn(chord[3], .487, -.33, .005, .53), .142, -.36, .25, .174)
    s.breakdown(16, 4, .242)
    return s.finish(tail=1.33, tap_beats=.746, drive=.921)


def redline():
    """Flying Start. A long, rising lead over octave bass and bright broken beats."""
    s = Studio('redline', 57802, 58, .81)
    # A major, E, C# minor, B. Each melody is written over two bars.
    chords = (
        (33, (52, 57, 61)), (40, (52, 56, 59)), (37, (52, 56, 61)),
        (35, (51, 54, 59)), (30, (54, 57, 61)), (32, (51, 56, 59)),
    )
    form = (
        (0, 1, 2, 3, 0, 1, 4, 3), (2, 3, 0, 1, 4, 5, 0, 3),
        (0, 1, 2, 3, 0, 1, 4, 3), (4, 0, 2, 3, 4, 5, 0, 3),
        (2, 3, 0, 1, 4, 5, 0, 3), (0, 1, 2, 3, 0, 1, 4, 3),
    )
    theme = (
        ((0, 69, 5.6), (6, 71, 1.8), (8, 73, 3.5), (12, 76, 5.9),
         (18, 75, 2.2), (21, 71, 4.1), (26, 68, 5.7)),
        ((0, 73, 6.1), (7, 76, 3), (10, 80, 5.3), (16, 78, 7.5),
         (24, 75, 3.4), (28, 71, 3.3)),
        ((0, 69, 3.2), (4, 73, 3.4), (8, 76, 5.4), (14, 73, 1.8),
         (16, 71, 7.5), (24, 68, 3.6), (28, 71, 3.5)),
        ((0, 66, 6.2), (7, 69, 2.8), (10, 73, 4.8), (16, 71, 5.3),
         (22, 75, 1.8), (24, 78, 4.1), (29, 75, 2.1)),
    )
    for bar in range(s.bars):
        s.bar(bar, .008)
        section, line = divmod(bar, 8)
        index = form[section][line]
        root, chord = chords[index]
        half = 24 <= bar < 28
        if line == 0:
            s.wind(3.8, .092)
            s.wind(2.67, .083, False, -.43)
        if half:
            s.stroke('k', (0, 10), .466)
            s.stroke('c', (8,), .309, .31, .29)
            s.stroke('h', (2, 6, 10, 14), .046, -.35)
        else:
            s.stroke('k', (0, 6, 10) if line % 2 == 0 else (0, 3, 8, 10), .611, wet=.023)
            s.stroke('s', (4, 12), .449, -.072)
            s.stroke('c', (4, 12), .257, .23, .144)
            s.stroke('h', range(0, 16, 2), .058, -.31)
            s.stroke('o', (6, 14), .057, .43)
            s.stroke('s', (2, 7, 11) if line % 2 else (3, 9, 15), .089, .26)
            if line == 7:
                s.stroke('t', (8, 10, 11, 13, 15), .222, -.32)
                s.stroke('c', (13, 14, 15), .194, .29)
        for i, step in enumerate((0, 2, 4, 7, 8, 10, 12, 14)):
            if half and i % 2:
                continue
            n = root + (0, 12, 0, 7, 0, 12, 0, 7)[i]
            d = s.beat * (.91 if half else .463)
            s.play(step, finger(n, d, .89), .376, space=.019)
            s.play(step, pulse(n + 12, d, .22), .114, -.12, .068)
        if section in (0, 2, 5):
            if line % 2 == 0:
                for step, note, length in theme[line // 2]:
                    d = length * s.beat / 4
                    s.play(step, horn(note, d, -.58, .0059, .79), .278, -.16, .199, .187)
                    if section == 5:
                        s.play(step, horn(note - 12, d, -.11, -.0041, .66), .161, .39, .226)
            for i, note in enumerate(chord):
                pan = -.68 + .68 * i
                s.play(0, keys(note, 1.38), .119, pan, .28)
                if section != 0:
                    for step in (2, 7, 10, 14):
                        s.play(step, pulse(note + 12, .119), .07, -pan, .148)
        else:
            # The arpeggio takes over the lead. A three-note pickup at the end
            # of each phrase sets up the next full-speed chorus.
            for i, step in enumerate(range(0, 16, 2)):
                note = chord[(0, 1, 2, 1, 0, 2, 1, 2)[i]] + (24 if i == 4 else 12)
                s.play(step, pulse(note, .19, .387), .174, .33 * (-1) ** i, .132, .194)
            for i, note in enumerate(chord):
                pan = -.55 + .55 * i
                if half:
                    s.play(0, polar(note, 1.82), .177, pan, .296)
                else:
                    for step in (0, 6, 11):
                        s.play(step, horn(note, .28, -.43, .006, .62), .147, pan, .176)
            if line % 2:
                for note, step in zip(chord, (10, 12, 14)):
                    s.play(step, keys(note + 12, .26), .167, -.23, .212)
        if 28 <= bar < 32:
            s.stroke('r', range(1, 16, 2), .114 + (bar - 28) * .017, .36)
    s.breakdown(24, 4, .291)
    return s.finish(tail=1.65, tap_beats=.742, drive=.94)

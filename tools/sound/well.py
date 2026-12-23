"""The Well. Original one-shots for hands, steel, ceramic masks and chains."""

import numpy as np

from banks import plate
from cues import master
from dsp import TAU, arc, bell, clock, curve, drop, drum, noise, stack, trim


WELL = ('pick_gun pick_knife toss_gun toss_knife punch slash dry slay bars guard_fire').split()


def well():
    # This generator is independent from the older courses' random streams.
    rng = np.random.default_rng(31407)
    out = {}

    def add(name, wave, level, wet=.083):
        out[name] = master(rng, wave, level, wet)

    def chip(length, low, high, decay=4.4):
        t = clock(length)
        return trim(noise(rng, t, low, high) * np.exp(-decay * t / length), .0004, .012)

    def swipe(length, at, low, high, weight=1):
        t = clock(length)
        pressure = curve(t, (0, 0), (at, 1), (length, 0)) ** 1.6
        air = noise(rng, t, low, high * .48)
        air += pressure * .55 * noise(rng, t, high * .48, high)
        return pressure * (air + weight * np.sin(arc(t, 500, 69, at * .75)))

    def catch(freq):
        return stack(.119,
                     (0, .71, chip(.047, 490, 8400)),
                     (.001, .82, plate(freq, .095, .66)),
                     (.008, .39, drum(rng, freq * .3, .08, .21)))

    # A two-part clack and a bright rising doublet distinguish catches in flight.
    add('pick_gun', stack(.202,
        (0, .72, catch(642)), (.021, .18, chip(.093, 760, 6300, 2.2)),
        (.061, 1, catch(419)), (.078, .36, plate(1631, .112))), -16.7)
    add('pick_knife', stack(.33,
        (0, .77, catch(731)), (.01, .4, swipe(.105, .032, 910, 8800, 0)),
        (.036, .65, plate(1760, .24)), (.062, .36, bell(98, .263))), -17.6)
    add('dry', stack(.113,
        (0, 1, catch(717)), (.038, .45, catch(513))), -19.0, .035)

    # No contact thump on a miss. Contact adds HIT or SLAY in the simulation.
    add('punch', stack(.155,
        (0, 1, swipe(.14, .034, 85, 2100, 1.7)),
        (.017, .34, chip(.099, 780, 4400)), (.021, .83, drop(202, 52, .126))), -15.0, .05)
    add('slash', stack(.245,
        (0, .93, swipe(.172, .041, 560, 10400, .8)),
        (.022, .56, swipe(.122, .036, 210, 2400, .62)),
        (.038, .49, plate(1397, .19, .82)), (.043, .26, plate(2086, .137))), -15.9)
    add('toss_gun', stack(.285,
        (0, .41, catch(530)), (.015, 1, swipe(.214, .051, 99, 3100, 1.48)),
        (.116, .29, swipe(.148, .029, 200, 2600, .74))), -16.7)
    add('toss_knife', stack(.314,
        (0, .38, plate(1760, .27)),
        *((.083 * i, .82 ** i, swipe(.127, .028, 600, 7900 - i * 740, .65)) for i in range(3))),
        -16.6)

    # A descending crack for incoming bolts. Keep its tail below the player pistol.
    add('guard_fire', stack(.347,
        (0, .76, chip(.115, 980, 5700, 6.6)), (0, 1, drop(642, 98, .149, .009)),
        (.004, .75, drum(rng, 142, .17, .61)),
        (.015, .59, drop(1420, 186, .195, .045)),
        (.054, .35, chip(.254, 210, 1700, 3.6))), -14.2, .18)

    # Mask fragments decay into a note at the end of the kill's time dilation.
    cracks = []
    for i in range(14):
        at = .012 + rng.random() ** 1.6 * .193
        cracks.append((at, rng.uniform(.11, .42) * (.97 - at * 3.7),
                       plate(rng.uniform(1190, 3530), rng.uniform(.036, .12))))
    add('slay', stack(.462,
        (0, .81, chip(.102, 800, 9500, 5.8)),
        (.002, 1.11, drum(rng, 91, .26, .67)),
        (.006, .97, drop(323, 58, .267, .021)),
        (.015, .72, chip(.151, 171, 1550)),
        (.054, .49, swipe(.24, .079, 230, 4700, .6)),
        (.098, .51, bell(81, .357, .96)), *cracks), -12.8, .117)

    # Short initial metal-on-stone hit, increasing chain speed, then a stop.
    t = clock(.535)
    grind = noise(rng, t, 60, 590) * (.51 + .35 * np.sin(TAU * (7 + 6.5 * t) * t))
    links = [(.035 + .061 * i - .0018 * i * i, .26 + .031 * i,
              catch(rng.uniform(287, 520))) for i in range(10)]
    add('bars', stack(.737,
        (0, .84, drum(rng, 102, .238)), (0, .6, plate(218, .306)),
        (.014, .78, trim(grind, .043, .112)), *links,
        (.464, .64, drum(rng, 74, .24)), (.469, .57, plate(173, .233))), -18.6, .17)
    assert set(out) == set(WELL)
    return out

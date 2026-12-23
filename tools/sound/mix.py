"""No-device tests of overlapping game events, with the gains in Soundtrack.java."""

import numpy as np
from scipy.io import wavfile

from dsp import frames


GAIN = {
    'foot': .30, 'fire': .46, 'impact': .25, 'hit': .36,
    'seal': .47, 'charged': .47, 'exit': .47, 'win': .60,
    'hunt': .41, 'strike': .41, 'ui': .34, 'ready': .46, 'restart': .46,
    'confirm': .46, 'bell': .46,
    'bars': .23, 'slay': .53, 'pick_gun': .37, 'pick_knife': .37,
    'punch': .44, 'slash': .44, 'toss_gun': .44, 'toss_knife': .44,
    'guard_fire': .42, 'dry': .38, 'guard_aim': .29, 'whiz': .28,
    'fly_kick': .40, 'stomp': .40, 'bash': .44,
}


def events(track):
    """The same sequence is replayed at four different phases of the music."""
    if track == 'well':
        return [
            (0, 'ready'), (.31, 'guard_aim'), (.47, 'foot1'), (.73, 'guard_fire'), (.81, 'slay'),
            (.81, 'stomp'), (.81, 'pick_gun'), (1.25, 'fire'), (1.25, 'seal'),
            (1.25, 'bars'), (1.25, 'bars'), (1.62, 'fire'), (1.62, 'slay'),
            (1.87, 'fire'), (1.87, 'hit'), (2.11, 'fire'), (2.11, 'slay'),
            (2.58, 'fire'), (2.58, 'shatter'), (2.78, 'dry'), (3.04, 'bash'), (3.15, 'toss_gun'),
            (3.24, 'hit'), (3.32, 'pick_knife'), (3.48, 'slash'), (3.48, 'slay'),
            (3.74, 'toss_knife'), (3.92, 'seal'), (3.92, 'bars'), (4.08, 'guard_fire'),
            (4.30, 'punch'), (4.30, 'hit'), (4.32, 'whiz'), (4.49, 'punch'), (4.49, 'slay'),
            (4.49, 'pick_gun'), (4.49, 'charged'), (4.76, 'demon'), (4.88, 'fly_kick'), (4.88, 'slay'),
            (5.20, 'seal'), (5.20, 'exit'), (5.20, 'bars'), (5.68, 'win'),
        ]
    if track in ('menu', 'cutline'):
        return [(0, 'ui'), (.106, 'ui'), (.247, 'confirm'), (.54, 'bell'),
                (1.21, 'ui'), (1.74, 'confirm'), (2.15, 'ready'), (4.7, 'restart')]
    if track in ('chase', 'middle', 'fury'):
        cues = [(0, 'ready'), (0, 'dash'), (.55, 'charged'), (.75, 'hunt'),
                (1.16, 'grapple'), (1.65, 'exit'), (1.83, 'demon'), (4.6, 'win')]
        for i in range(10):
            time = i * 22 / 120
            cues.extend(((time, 'fire'), (time, ('impact', 'hit', 'shatter', 'seal')[i % 4])))
        for i in range(8):
            cues.append((i * .23, f'foot{i % 4 + 1}'))
        for i in range(22):
            time = 1.94 + i * 14 / 120
            cues.append((time, 'fire'))
            if i % 3 == 0:
                cues.append((time, 'shatter'))
            if i % 5 == 0:
                cues.append((time, 'dash'))
        return cues
    if track in ('snowfall', 'avalanche'):
        # A thrown tool, a magnet catch, a double rotor failure and a spring leap.
        cues = [
            (0, 'dash'), (.28, 'hunt'), (.488, 'jump'), (.574, 'grapple'),
            (.72, 'break'), (.75, 'strike'), (.851, 'boost'), (1.02, 'land'),
            (1.33, 'slide'), (1.71, 'hurt'), (1.87, 'grapple'), (2.16, 'boost'),
            (2.4, 'charged'), (2.62, 'dash'), (2.92, 'parry'), (2.92, 'break'),
            (3.24, 'land'), (3.47, 'grapple'), (3.69, 'break'), (3.83, 'boost'),
            (4.08, 'dash'), (4.27, 'break'), (4.27, 'exit'), (4.87, 'win'),
        ]
        for i, (at, weapon) in enumerate(((0, ''), (.193, ''), (.391, ''), (.96, '2'),
                                         (1.271, '2'), (1.93, '0'), (2.29, '3'),
                                         (2.53, '3'), (3.92, ''), (4.11, ''))):
            cues.extend(((at, 'fire' + weapon), (at, ('hit', 'impact', 'break')[i % 3])))
            if weapon == '3':
                cues.append((at, 'break'))
        cues += [(i * .237, f'foot{i % 4 + 1}') for i in range(5)]
        return [(t, 'snow_' + key) for t, key in cues]
    # Harbor sprint: fastest footsteps, track transfer, fall and checkpoint reset.
    cues = [
        (0, 'dash'), (.64, 'jump'), (.81, 'seal'), (.94, 'grapple'),
        (1.34, 'jump'), (1.55, 'parry'), (1.72, 'jump'), (1.79, 'seal'),
        (1.96, 'land'), (2.04, 'slide'), (2.33, 'hunt'), (2.61, 'boost'),
        (2.69, 'dash'), (3.16, 'hurt'), (3.44, 'locked'), (3.82, 'seal'),
        (4.16, 'boost'), (4.29, 'dash'), (4.72, 'land'), (4.72, 'win'),
    ]
    for base in (0, 3.45):
        cues += [(base + i * .146, f'foot{i % 4 + 1}') for i in range(5)]
    return [(t, 'port_' + key) for t, key in cues]


def check_mix(name, song, output, measure):
    cues = events(name)
    names = {key for _, key in cues}
    sounds = {n: wavfile.read(output / f'{n}.wav')[1] / 32768. for n in names}
    last = max(frames(t) + len(sounds[key]) for t, key in cues)
    effects = np.zeros(max(frames(7), last))
    for at, key in cues:
        kind = key.rsplit('_', 1)[-1].rstrip('01234')
        effect = sounds[key]
        effects[frames(at):frames(at) + len(effect)] += GAIN.get(key, GAIN.get(kind, .52)) * effect
    # Assume no distance, pitch change or pan. Identical simultaneous effects
    # then reinforce one another instead of being spread apart by the game.
    beds = [song[frames(t):frames(t) + len(effects)] for t in (0, 11.35, 27.19, 42.71)]
    peaks = []
    for music_gain, effects_gain in ((.70 * .65, .85), (.70, 1.)):
        mix = np.vstack([bed * music_gain + effects[:, None] * effects_gain for bed in beds])
        peaks.append(measure(mix)[1])
    print(f'  {len(cues)} cues x 4 starts, default/full reference {peaks[0]:.1f}/{peaks[1]:.1f} dBTP')
    if max(peaks) >= -1:
        raise ValueError(f'{name} needs more headroom in the stress mix')

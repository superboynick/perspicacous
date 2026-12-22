# /// script
# requires-python = ">=3.11,<3.14"
# dependencies = ["numpy==2.2.6", "scipy==1.17.1"]
# ///
"""Render or audit the original LAST BELL game audio, without audio playback."""

import argparse
import json
import re
from pathlib import Path
from subprocess import run

import numpy as np
from scipy.io import wavfile
from scipy.signal import resample_poly

from cues import cues
from dsp import RATE, frames, peak, rms
from score import TRACKS, battle, menu, middle


OUTPUT = Path(__file__).resolve().parents[2] / 'src/main/resources/audio'
PCM = ['-f', 'f32le', '-ar', str(RATE), '-ac', '2']
EFFECTS = (
    'foot1 foot2 foot3 foot4 jump land slide dash grapple fire hit shatter '
    'seal hurt hunt strike death demon exit win ui confirm restart bell ready boost parry '
    'impact charged locked'
).split()


def db(value):
    return 20 * np.log10(max(value, 1e-12))


def ffmpeg(args, audio=None):
    data = None if audio is None else audio.astype('<f4').tobytes()
    cmd = ['ffmpeg', '-hide_banner', '-nostats', *args]
    result = run(cmd, input=data, capture_output=True)
    if result.returncode:
        raise RuntimeError(result.stderr.decode(errors='replace'))
    return result


def measure(audio):
    """Integrated loudness in LUFS and intersample true peak in dBTP."""
    args = [*PCM, '-i', '-', '-af', 'ebur128=peak=true:framelog=quiet', '-f', 'null', '-']
    report = ffmpeg(args, audio).stderr.decode(errors='replace')
    loudness = re.search(r'I:\s+(-?[\d.]+) LUFS', report)
    maximum = re.search(r'Peak:\s+(-?[\d.]+) dBFS', report)
    if not loudness or not maximum:
        raise RuntimeError(report)
    return float(loudness[1]), float(maximum[1])


def effects():
    for name, x in cues().items():
        pcm = np.rint(x * 32767).astype(np.int16)
        wavfile.write(OUTPUT / f'{name}.wav', RATE, pcm)


def music(name):
    if name == 'menu':
        x = menu()
    elif name == 'middle':
        x = middle()
    else:
        x = battle(name == 'fury')
    target = TRACKS[name][2]
    integrated, true_peak = measure(x)
    gain = min(target - integrated, -2.55 - true_peak)
    print(f'{name}: source {integrated:.1f} LUFS, {true_peak:.1f} dBTP, gain {gain:+.1f} dB')
    output = OUTPUT / f'{name}.ogg'
    serial = 731 + list(TRACKS).index(name)
    ffmpeg([*PCM, '-i', '-', '-c:a', 'libvorbis', '-q:a', '4.5', '-fflags',
            '+bitexact', '-flags:a', '+bitexact', '-serial_offset', str(serial),
            '-y', str(output)], x * 10 ** (gain / 20))


def check_effects():
    files = {f.stem for f in OUTPUT.glob('*.wav')}
    if files != set(EFFECTS):
        raise ValueError(f'Unexpected or missing WAV files: {files ^ set(EFFECTS)}')
    peaks = []
    for name in EFFECTS:
        rate, x = wavfile.read(OUTPUT / f'{name}.wav')
        if rate != RATE or x.dtype != np.int16 or x.ndim != 1:
            raise ValueError(f'{name} must be mono 16-bit PCM at {RATE} Hz')
        x = x / 32768.
        loudest = db(peak(resample_poly(x, 4, 1)))
        peaks.append(loudest)
        if abs(x.mean()) > .001 or x[0] != 0 or x[-1] != 0:
            raise ValueError(f'{name} has an abrupt edge or excess DC offset')
        if not -35 < db(rms(x)) < -15 or loudest > -2:
            raise ValueError(f'{name} has an unsafe level or excessive headroom')
        if not .04 * RATE < len(x) < 3 * RATE:
            raise ValueError(f'{name} must be a short one-shot')
    print(f'{len(peaks)} effects: mono PCM16, maximum 4x oversampled peak {max(peaks):.2f} dB')


def check_music(name):
    path = OUTPUT / f'{name}.ogg'
    bpm, bars, target = TRACKS[name]
    expected = frames(bars * 4 * 60 / bpm)
    probe = run(['ffprobe', '-v', 'error', '-show_streams', '-of', 'json', str(path)],
                capture_output=True, check=True)
    stream, = json.loads(probe.stdout)['streams']
    if (stream['codec_name'], stream['channels'], int(stream['sample_rate'])) != ('vorbis', 2, RATE):
        raise ValueError(f'{name} must be stereo Vorbis at {RATE} Hz')
    raw = ffmpeg(['-v', 'error', '-i', str(path), *PCM, '-']).stdout
    x = np.frombuffer(raw, dtype='<f4').reshape(-1, 2)
    loudness, true_peak = measure(x)
    edge = db(peak(x[0] - x[-1]))
    side = db(rms(x[:, 0] - x[:, 1]) / rms(x[:, 0] + x[:, 1]))
    print(f'{name}: {len(x) / RATE:.6f} s, {len(x) - expected:+d} frames, '
          f'{loudness:.1f} LUFS, {true_peak:.1f} dBTP, seam {edge:.1f} dB, side/mid {side:.1f} dB')
    if len(x) != expected or int(stream['duration_ts']) != expected:
        raise ValueError(f'{name} no longer loops on the bar')
    if abs(target - loudness) > 1.1 or true_peak > -1.5:
        raise ValueError(f'{name} needs a mix adjustment')
    if edge > -50 or not -28 < side < -2:
        raise ValueError(f'{name} has an abrupt loop edge or unstable stereo image')
    return x


def check_mix(song):
    """Stress simultaneous cues at reference gains, with no distance attenuation."""
    sounds = {n: wavfile.read(OUTPUT / f'{n}.wav')[1] / 32768. for n in EFFECTS}
    events = [(0, 'ready', .39), (0, 'dash', .55), (.55, 'charged', .47),
              (.75, 'hunt', .53), (1.16, 'grapple', .55), (1.65, 'exit', .47),
              (1.83, 'demon', .54), (4.6, 'win', .60)]
    # Simultaneous projectile and collision, then a faster transformed burst.
    for i in range(10):
        time = i * 22 / 120
        hit = ('impact', 'hit', 'shatter', 'seal')[i % 4]
        events.extend(((time, 'fire', .46), (time, hit, .25 if hit == 'impact' else .47)))
    for i in range(8):
        events.append((i * .23, f'foot{i % 4 + 1}', .30))
    for i in range(22):
        time = 1.94 + i * 14 / 120
        events.append((time, 'fire', .46))
        if i % 3 == 0:
            events.append((time, 'shatter', .47))
        if i % 5 == 0:
            events.append((time, 'dash', .55))
    effects_bus = np.zeros(frames(7))
    for at, name, gain in events:
        effect = sounds[name]
        effects_bus[frames(at):frames(at) + len(effect)] += gain * effect
    # Different starting positions catch constructive interference with drums.
    mixes = [song[frames(t):frames(t) + len(effects_bus)] * .55 + effects_bus[:, None]
             for t in (0, 11.35, 27.19, 42.71)]
    _, true_peak = measure(np.vstack(mixes))
    print(f'Reference mix: {len(events)} cues over 4 different starts, {true_peak:.1f} dBTP')
    if true_peak >= -1:
        raise ValueError('Combined cue peaks need more headroom')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--only', choices=['effects', *TRACKS])
    parser.add_argument('--check', action='store_true', help='Audit files already on disk')
    args = parser.parse_args()
    if not args.check:
        OUTPUT.mkdir(parents=True, exist_ok=True)
    if args.only in (None, 'effects'):
        if not args.check:
            effects()
        check_effects()
    for name in TRACKS:
        if args.only in (None, name):
            if not args.check:
                music(name)
            song = check_music(name)
            if name == 'fury' and args.only is None:
                check_mix(song)

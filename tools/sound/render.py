# /// script
# requires-python = ">=3.11,<3.14"
# dependencies = ["numpy==2.2.6", "scipy==1.17.1"]
# ///
"""Render or audit the CUTLINE game collection, without audio playback."""

import argparse
import json
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

import numpy as np
from scipy.io import wavfile
from scipy.signal import resample_poly

from audio_io import PCM, ffmpeg, measure
from banks import SNOW, PORT, whiteout, breakline
from collection import cutline, snowfall, avalanche, wake, redline
from cues import cues
from dsp import RATE, frames, peak, rms
from mix import check_mix
from score import TRACKS, battle, menu, middle
from well import WELL, well


OUTPUT = Path(__file__).resolve().parents[2] / 'src/main/resources/audio'
EFFECTS = (
    'foot1 foot2 foot3 foot4 jump land slide dash grapple fire hit shatter '
    'seal hurt hunt strike death demon exit win ui confirm restart bell ready boost parry '
    'impact charged locked'
).split()
EFFECTS += WELL + ['snow_' + name for name in SNOW] + ['port_' + name for name in PORT]


def db(value):
    return 20 * np.log10(max(value, 1e-12))


def effects(directory):
    for name, x in (cues() | whiteout() | breakline() | well()).items():
        pcm = np.rint(x * 32767).astype(np.int16)
        wavfile.write(directory / f'{name}.wav', RATE, pcm)


def music(name, directory):
    scores = {
        'menu': menu, 'middle': middle, 'chase': lambda: battle(False),
        'fury': lambda: battle(True), 'cutline': cutline, 'snowfall': snowfall,
        'avalanche': avalanche, 'wake': wake, 'redline': redline,
    }
    x = scores[name]()
    target = TRACKS[name][2]
    integrated, true_peak = measure(x)
    gain = min(target - integrated, -2.55 - true_peak)
    print(f'{name}: source {integrated:.1f} LUFS, {true_peak:.1f} dBTP, gain {gain:+.1f} dB')
    output = directory / f'{name}.ogg'
    serial = 731 + list(TRACKS).index(name)
    ffmpeg([*PCM, '-i', '-', '-c:a', 'libvorbis', '-q:a', '4.5', '-fflags',
            '+bitexact', '-flags:a', '+bitexact', '-serial_offset', str(serial),
            '-y', str(output)], x * 10 ** (gain / 20))


def check_effects(directory):
    files = {f.stem for f in directory.glob('*.wav')}
    if files != set(EFFECTS):
        raise ValueError(f'Unexpected or missing WAV files: {files ^ set(EFFECTS)}')
    peaks = []
    for name in EFFECTS:
        rate, x = wavfile.read(directory / f'{name}.wav')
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


def check_music(name, directory):
    path = directory / f'{name}.ogg'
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


def process(directory, args):
    if args.only in (None, 'effects'):
        if not args.check:
            effects(directory)
        check_effects(directory)
    for name in TRACKS:
        if args.only in (None, name):
            if not args.check:
                music(name, directory)
            song = check_music(name, directory)
            if args.only is None:
                check_mix(name, song, directory, measure)
                if name == "chase":
                    check_mix("well", song, directory, measure)
    if args.only is None:
        files = {f.stem for f in directory.glob('*.ogg')}
        if files != set(TRACKS):
            raise ValueError(f'Unexpected or missing Ogg files: {files ^ set(TRACKS)}')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--only', choices=['effects', *TRACKS])
    action = parser.add_mutually_exclusive_group()
    action.add_argument('--check', action='store_true', help='Audit files already on disk')
    action.add_argument('--verify-rebuild', action='store_true',
                        help='Rebuild separately and compare bytes without replacing assets')
    args = parser.parse_args()
    if args.check:
        process(OUTPUT, args)
        return
    # Keep the last good assets intact until every selected track passes.
    with TemporaryDirectory(prefix='.render-', dir=Path(__file__).resolve().parent) as tmp:
        staging = Path(tmp)
        process(staging, args)
        changes = []
        paths = sorted(staging.iterdir())
        for path in paths:
            current = OUTPUT / path.name
            if not current.exists() or current.read_bytes() != path.read_bytes():
                changes.append(path)
        if args.verify_rebuild:
            if changes:
                raise ValueError(f'Rebuild differs: {[p.name for p in changes]}')
            print(f'{len(paths)} assets reproduced byte for byte')
        else:
            OUTPUT.mkdir(parents=True, exist_ok=True)
            for path in changes:
                path.replace(OUTPUT / path.name)
            print(f'{len(paths)} assets checked, {len(changes)} changed')


if __name__ == '__main__':
    main()

"""Mix a 60 fps CUTLINE edit from frame/kind/asset/gain/start[/pan] TSV. No playback."""

import argparse
import json
import math
import re
import wave
from dataclasses import dataclass
from functools import lru_cache
from fractions import Fraction
from pathlib import Path
from subprocess import run

import numpy as np

from audio_io import PCM, RATE, ffmpeg, measure


AUDIO = Path(__file__).resolve().parents[2] / 'src/main/resources/audio'
FPS = 60
FRAME = RATE // FPS  # 735 stereo PCM frames per video frame, no rounding drift.


@dataclass(frozen=True)
class Cue:
    frame: int
    kind: str
    asset: str
    gain: float
    start: float
    pan: float = 0.


def read_timeline(path):
    events = []
    text = path.read_text(encoding='utf-8-sig')
    for number, line in enumerate(text.splitlines(), 1):
        if not line.strip():
            continue
        try:
            frame, kind, asset, gain, offset, *extra = (s.strip() for s in line.split('\t'))
            if len(extra) > 1 or extra and kind != 'fx':
                raise ValueError('only fx accepts a sixth field for pan')
            pan = float(extra[0]) if extra else 0.
            if not -1 <= pan <= 1:
                raise ValueError('pan must be in [-1, 1]')
            if not re.fullmatch('[0-9]+', frame):
                raise ValueError('frame must be a nonnegative integer')
            if kind not in ('beat', 'cut', 'fx', 'end'):
                raise ValueError(f'unknown event {kind!r}')
            if kind in ('beat', 'fx'):
                if not re.fullmatch('[a-zA-Z0-9_][a-zA-Z0-9_-]*', asset):
                    raise ValueError('use a file stem without path or extension')
            elif asset != '-':
                raise ValueError(f'{kind} expects "-" in the asset column')
            amp, seconds = float(gain), float(offset)
            if not all(math.isfinite(v) and v >= 0 for v in (amp, seconds)):
                raise ValueError('gain and start must be finite and nonnegative')
            events.append(Cue(int(frame), kind, asset, amp, seconds, pan))
        except ValueError as exc:
            raise ValueError(f'{path}:{number}: {exc}') from exc
    ends = [e for e in events if e.kind == 'end']
    if len(ends) != 1 or ends[0].frame == 0:
        raise ValueError('use exactly one end row with the total number of video frames')
    total = ends[0].frame
    if any(e.frame >= total and e.kind != 'end' for e in events):
        raise ValueError(f'end is exclusive, the last valid event frame is {total - 1}')
    if total * FRAME * 4 + 36 >= 2 ** 32:
        raise ValueError('the edit exceeds the standard PCM WAV file size limit')
    return sorted(events, key=lambda row: row.frame)


@lru_cache(maxsize=3)
def song(path):
    raw = ffmpeg(['-v', 'error', '-i', str(path), *PCM, '-']).stdout
    audio = np.frombuffer(raw, dtype='<f4').reshape(-1, 2)
    if not len(audio):
        raise ValueError(f'{path} contains no audio frames')
    return audio


@lru_cache(maxsize=96)
def effect(path):
    with wave.open(str(path), 'rb') as wav:
        if wav.getnchannels() not in (1, 2) or wav.getsampwidth() != 2 or wav.getframerate() != RATE:
            raise ValueError(f'{path} must be 44.1 kHz mono or stereo PCM16')
        data = wav.readframes(wav.getnframes())
        return np.frombuffer(data, dtype='<i2').reshape(-1, wav.getnchannels()) / np.float32(32768)


def lay_music(mix, controls, directory, crossfade, cut_fade):
    # For multiple controls on the same frame the final one wins. FX are
    # independent, even when a music change falls on that exact frame.
    actions = list({event.frame: event for event in controls}.values())
    transitions = [0] * len(actions)
    for i in range(1, len(actions) - 1):
        action = actions[i]
        if actions[i - 1].kind == 'beat':
            length = cut_fade if action.kind == 'cut' else crossfade
            transitions[i] = min(length, actions[i + 1].frame - action.frame) * FRAME

    for i, event in enumerate(actions):
        if event.kind != 'beat':
            continue
        source = directory / (event.asset + '.ogg')
        if not source.is_file():
            source = source.with_suffix('.wav')
        if not source.is_file():
            raise ValueError(f'frame {event.frame}: missing music {event.asset!r}')
        data = song(source)
        begin = event.frame * FRAME
        incoming, outgoing = transitions[i], transitions[i + 1]
        stop = actions[i + 1].frame * FRAME + outgoing
        offset = round(event.start * RATE) % len(data)
        layer = np.empty((stop - begin, 2), dtype=np.float32)
        cursor = 0
        while cursor < len(layer):
            count = min(len(layer) - cursor, len(data) - offset)
            layer[cursor:cursor + count] = data[offset:offset + count]
            cursor += count
            offset = 0
        layer *= event.gain
        if not incoming and event.start > 0 and (i == 0 or actions[i - 1].kind == 'cut'):
            incoming = min(132, len(layer))  # round an arbitrary seek edge for 3 ms
        if incoming:
            layer[:incoming] *= np.sin(np.linspace(0, np.pi / 2, incoming))[:, None]
        if outgoing:
            layer[-outgoing:] *= np.cos(np.linspace(0, np.pi / 2, outgoing))[:, None]
        mix[begin:stop] += layer


def mix_timeline(events, directory, crossfade=9, cut_fade=5, fade=15):
    length = events[-1].frame * FRAME
    mix = np.zeros((length, 2), dtype=np.float32)
    controls = [event for event in events if event.kind != 'fx']
    lay_music(mix, controls, directory, crossfade, cut_fade)
    for event in events:
        if event.kind != 'fx':
            continue
        source = directory / (event.asset + '.wav')
        if not source.is_file():
            raise ValueError(f'frame {event.frame}: missing effect {event.asset!r}')
        pcm = effect(source)
        offset = round(event.start * RATE)
        if offset >= len(pcm):
            raise ValueError(f'frame {event.frame}: start exceeds duration of {source.name}')
        begin = event.frame * FRAME
        count = min(length - begin, len(pcm) - offset)
        layer = pcm[offset:offset + count] * event.gain
        if event.pan:
            # The mono one-shots retain their combined energy. Stereo FX use balance.
            balance = np.sqrt([1 - event.pan, 1 + event.pan]).astype(np.float32)
            layer = layer * balance
        if offset:
            n = min(44, count)
            layer[:n] *= np.linspace(0, 1, n)[:, None]
        mix[begin:begin + count] += layer
    end_fade = min(length, fade * FRAME)
    if end_fade:
        mix[-end_fade:] *= np.cos(np.linspace(0, np.pi / 2, end_fade))[:, None] ** 2
    if not np.isfinite(mix).all():
        raise ValueError('mix exceeds the floating-point range')
    return mix


def limit(mix):
    """Anticipate peaks on 1/300 s blocks. No samples are delayed or removed."""
    block = FRAME // 5
    peaks = np.max(np.abs(mix).reshape((-1, block * 2)), axis=1)
    ceiling = 10 ** (-2.0 / 20)
    gain = np.minimum(1., ceiling / np.maximum(peaks, 1e-8))
    if np.all(gain == 1):
        return
    # Open the limiter over 110 ms. A backward pass starts attenuation before
    # each peak. Both ends of each block stay below its safe linear gain.
    release = math.exp(-block / (RATE * .11))
    for i in range(1, len(gain)):
        gain[i] = min(gain[i], 1 + release * (gain[i - 1] - 1))
    for i in range(len(gain) - 2, -1, -1):
        gain[i] = min(gain[i], 1 + .61 * (gain[i + 1] - 1))
    edges = np.minimum(np.r_[gain[0], gain], np.r_[gain, gain[-1]])
    t = np.arange(block, dtype=np.float32) / block
    envelope = edges[:-1, None] * (1 - t) + edges[1:, None] * t
    mix *= envelope.reshape(-1, 1)


def master(mix, target):
    before, peak = measure(mix)
    print(f'Input {before:.1f} LUFS, {peak:.1f} dBTP')
    if target is None:
        if np.max(np.abs(mix)) > 1:
            raise ValueError('raw mix clips, reduce gains or omit --raw')
    else:
        # Below 400 ms the EBU gate can report silence for a valid short sting.
        if before > -69.9:
            mix *= 10 ** (min(12., target - before) / 20)
        limit(mix)
    pcm = np.rint(mix * (32768 if target is None else 32767)).clip(-32768, 32767).astype('<i2')
    level, true_peak = measure(pcm.astype(np.float32) / 32768)
    if target is not None and true_peak > -1.5:
        pcm = np.rint(pcm * (10 ** ((-1.65 - true_peak) / 20))).astype('<i2')
        level, true_peak = measure(pcm.astype(np.float32) / 32768)
    if target is not None and true_peak > -1.5:
        raise ValueError('insufficient intersample peak headroom')
    print(f'Output {level:.1f} LUFS, {true_peak:.1f} dBTP')
    return pcm


def check_video(path, total):
    """Optional guard for a batch of real captures. Never trim a mismatched edit."""
    result = run(['ffprobe', '-v', 'error', '-select_streams', 'v:0', '-count_frames',
                  '-show_entries', 'stream=avg_frame_rate,r_frame_rate,nb_read_frames',
                  '-of', 'json', str(path)], capture_output=True)
    if result.returncode:
        raise ValueError(result.stderr.decode(errors='replace'))
    streams = json.loads(result.stdout)['streams']
    if not streams:
        raise ValueError(f'{path} has no video stream')
    video = streams[0]
    for key in ('avg_frame_rate', 'r_frame_rate'):
        value = video.get(key, '')
        if not re.fullmatch(r'[0-9]+/[1-9][0-9]*', value) or Fraction(value) != FPS:
            raise ValueError(f'{path}: expected 60 fps, found {key}={value!r}')
    actual = video.get('nb_read_frames', '?')
    if str(actual) != str(total):
        raise ValueError(f'{path}: counted {actual} frames, timeline ends at {total}')
    print(f'{path}: verified {total} frames at {FPS} fps')


def export(timeline, output, directory, crossfade, cut_fade, fade, target, video=None):
    if output.suffix.lower() != '.wav' or output.resolve() == timeline.resolve():
        raise ValueError('use a separate .wav output file')
    if output.resolve().is_relative_to(AUDIO.resolve()):
        raise ValueError('write the reel outside the source audio library')
    events = read_timeline(timeline)
    if any(output.resolve() == (directory / (e.asset + '.wav')).resolve() for e in events):
        raise ValueError('the reel cannot overwrite a source asset')
    if video is not None:
        check_video(video, events[-1].frame)
    mix = mix_timeline(events, directory, crossfade, cut_fade, fade)
    pcm = master(mix, target)
    output.parent.mkdir(parents=True, exist_ok=True)
    with wave.open(str(output), 'wb') as wav:
        wav.setparams((2, 2, RATE, len(pcm), 'NONE', 'not compressed'))
        wav.writeframes(pcm.tobytes())
    total = events[-1].frame
    with wave.open(str(output), 'rb') as wav:
        if wav.getnframes() != total * FRAME or wav.getframerate() != RATE:
            raise ValueError('exported WAV duration mismatch')
    print(f'{output}: {total} video frames, {len(pcm)} PCM frames, {total / FPS:.6f} s')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('timeline', type=Path)
    parser.add_argument('output', type=Path)
    parser.add_argument('--audio-dir', type=Path, default=AUDIO)
    parser.add_argument('--video', type=Path, help='verify a 60 fps capture against the end row')
    parser.add_argument('--crossfade', type=int, default=9, help='beat crossfade in frames')
    parser.add_argument('--cut-fade', type=int, default=5, help='music release after cut, in frames')
    parser.add_argument('--fade', type=int, default=15, help='final fade before end, in frames')
    level = parser.add_mutually_exclusive_group()
    level.add_argument('--lufs', type=float, default=-16., help='target integrated loudness')
    level.add_argument('--raw', action='store_true', help='preserve gains, fail on sample clipping')
    args = parser.parse_args()
    if min(args.crossfade, args.cut_fade, args.fade) < 0:
        parser.error('fade lengths must be nonnegative')
    if not math.isfinite(args.lufs) or args.lufs > 0:
        parser.error('supply a finite, nonpositive LUFS target')
    try:
        export(args.timeline, args.output, args.audio_dir, args.crossfade, args.cut_fade,
               args.fade, None if args.raw else args.lufs, args.video)
    except (ValueError, OSError, OverflowError, RuntimeError, wave.Error) as error:
        parser.error(str(error))


if __name__ == '__main__':
    main()

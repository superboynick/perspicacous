"""Synchronize real TwinAudio effects to 60 fps video, with a single continuous score.
Uses the Windows game JAR, NumPy and FFmpeg. All decoding is in memory, without playback.
"""

import argparse
import csv
from dataclasses import dataclass
import io
import math
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import wave
from zipfile import ZipFile

import numpy as np


RATE = 48_000
FPS = 60
FRAME = RATE // FPS
TARGET = -15.5
# Retain intersample headroom after a second, lossy encode in the final video.
TRUE_PEAK = -2.7
LIMITER_CEILING = -3.3
SCORE = "redline"
# Flying Start has 48 bars at 180 BPM. Starting on bar 2 puts the return of
# full-speed drums (bar 29) on the transformation at exactly 00:36.000.
OFFSET = 4 * RATE // 3
PCM = ["-f", "f32le", "-ar", str(RATE), "-ac", "2"]


def ffmpeg(args, source):
    p = subprocess.run(["ffmpeg", "-nostdin", "-hide_banner", "-nostats", *args],
                       input=source, capture_output=True, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
    if p.returncode:
        raise RuntimeError(p.stderr.decode(errors="replace"))
    return p


def measure(signal):
    """ITU-R BS.1770 integrated loudness and reconstructed peak via FFmpeg."""
    report = ffmpeg([*PCM, "-i", "pipe:0", "-af", "ebur128=peak=true:framelog=quiet",
                     "-f", "null", "-"], signal.astype("<f4", copy=False).tobytes()).stderr.decode(errors="replace")
    level = re.search(r"I:\s+(-?(?:[\d.]+|inf)) LUFS", report)
    peak = re.search(r"Peak:\s+(-?(?:[\d.]+|inf)) dBFS", report)
    if not level or not peak:
        raise RuntimeError(report)
    return float(level[1]), float(peak[1])


def game_jar(app):
    app = Path(app)
    if app.is_file() and app.suffix.lower() == ".jar":
        return app
    root = app / "app" if (app / "app").is_dir() else app
    jars = list(root.glob("cutline*.jar"))
    if len(jars) != 1:
        raise ValueError(f"Expected one cutline JAR in {root}, found {len(jars)}")
    return jars[0]


@dataclass
class Voice:
    frame: int
    name: str
    gain: float
    pitch: float
    pan: float
    stop: int | None = None


def read_take(take):
    source = Path(take)
    if source.is_dir():
        source /= "duet.tsv"
    commands = []
    notes = []
    active = {}
    last = -1
    closed = False
    with source.open(encoding="utf-8-sig", newline="") as stream:
        rows = csv.reader(stream, delimiter="\t")
        if next(rows, None) != "frame event id voice gain pitch pan".split():
            raise ValueError(f"Unexpected event table {source}")
        for n, row in enumerate(rows, 2):
            if len(row) != 7 or closed:
                raise ValueError(f"Unexpected row at line {n}")
            stamp, event, name, voice, gain, pitch, pan = row
            frame, voice = int(stamp), int(voice)
            gain, pitch, pan = float(gain), float(pitch), float(pan)
            if frame < max(last, 0) or not all(math.isfinite(x) for x in (gain, pitch, pan)):
                raise ValueError(f"Invalid timestamp or playback parameter at line {n}")
            last = frame
            if event == "end":
                if voice != len(commands):
                    raise ValueError("Capture voice count mismatch")
                closed = True
                continue
            if not re.fullmatch("[a-z_0-9]+", name):
                raise ValueError(f"Invalid resource at line {n}")
            if event.startswith("music_"):
                if event == "music_play":
                    notes.append((frame, name))
                continue
            if event == "play":
                if voice != len(commands)+1 or not (0 <= gain <= 1.001 and 0.5 <= pitch <= 2 and abs(pan) <= 1):
                    raise ValueError(f"Invalid voice at line {n}")
                v = Voice(frame, name, gain, pitch, pan)
                commands.append(v)
                active.setdefault(name, {})[voice] = v
            elif event == "stop":
                # A stop only affects voices already running, even within a single frame.
                if voice == 0:
                    for v in active.pop(name, {}).values():
                        v.stop = frame
                else:
                    v = active.get(name, {}).pop(voice, None)
                    if v is not None:
                        v.stop = frame
            else:
                raise ValueError(f"Unknown event {event!r}")
    if not closed:
        raise ValueError("Missing end marker. Dispose the game sound and close DuetClips first.")
    return commands, notes, last


def effect(bank, name, pitch):
    source = bank.read(f"audio/{name}.wav")
    with wave.open(io.BytesIO(source), "rb") as stream:
        if (stream.getnchannels(), stream.getsampwidth()) != (1, 2):
            raise ValueError(f"Expected a mono PCM16 effect for {name}")
        step = stream.getframerate() * pitch / RATE
        samples = np.frombuffer(stream.readframes(stream.getnframes()), dtype="<i2") / np.float32(32768)
    # Symmetric 40-tap Lanczos interpolation. Each effect's first sample lands
    # right on the frame boundary without an added resampler group delay.
    radius = 20
    cutoff = min(1., 1. / step)
    offsets = np.arange(1-radius, radius+1)
    padded = np.pad(samples, radius)
    output = np.empty(math.ceil(len(samples) / step), np.float32)
    for start in range(0, len(output), 4096):
        stop = min(len(output), start+4096)
        pos = (np.arange(start, stop) * step)[:, None]
        indices = np.floor(pos).astype(int) + offsets
        d = pos - indices
        kernel = np.sinc(d * cutoff) * np.sinc(d / radius)
        output[start:stop] = (kernel * padded[indices + radius]).sum(axis=1) / kernel.sum(axis=1)
    return output


def effects(bank, commands, frames):
    cache = {}
    total = frames * FRAME
    stem = np.zeros((total, 2), np.float32)
    played, muted, cut = 0, 0, 0
    energy = np.zeros((2, 2), dtype=float)
    for v in commands:
        if v.frame >= frames:
            continue
        first = v.frame * FRAME
        last = total if v.stop is None else min(total, v.stop * FRAME)
        if first >= last:
            muted += 1
            continue
        ident = v.name, v.pitch
        if ident not in cache:
            cache[ident] = effect(bank, *ident)
        mono = cache[ident]
        count = min(len(mono), last-first)
        angle = (v.pan + 1) * math.pi / 4
        pair = v.gain * np.array([math.cos(angle), math.sin(angle)], np.float32)
        layer = mono[:count, None] * pair
        if count < len(mono) and last < total:
            cut += 1
            # The last 4 ms approach zero before a hard transport stop.
            fade = min(count, 192)
            layer[-fade:] *= np.cos(np.linspace(0, np.pi/2, fade))[:, None] ** 2
        if v.pan != 0:
            energy[int(v.pan > 0)] += (layer * layer).sum(axis=0, dtype=float)
        stem[first:first+count] += layer
        played += 1
    stats = [played, muted, cut, len(cache)]
    for lane in (0, 1):
        own, other = energy[lane, lane], energy[lane, 1-lane]
        stats.append(10 * math.log10(own / max(1e-25, other)) if own else 0.)
    return stem, stats


def score(bank, total):
    raw = ffmpeg(["-v", "error", "-i", "pipe:0", *PCM, "pipe:1"],
                 bank.read(f"audio/{SCORE}.ogg")).stdout
    stereo = np.frombuffer(raw, dtype="<f4").reshape(-1, 2)
    if not len(stereo):
        raise ValueError("Missing score")
    if OFFSET + total <= len(stereo):
        return stereo[OFFSET:OFFSET+total].copy()
    # Only needed for edits longer than the 60-second master.
    return stereo[(OFFSET + np.arange(total)) % len(stereo)]


def expand(values, block):
    t = (np.arange(block, dtype=np.float32) / block)[None, :]
    return (values[:-1, None] * (1-t) + values[1:, None] * t).reshape(-1, 1)


def music_envelope(stem):
    """Pull the music back at most 2.1 dB under foreground transients."""
    block = 200
    rms = np.sqrt(np.mean((stem * stem).reshape(-1, block*2), axis=1))
    target = np.clip((rms - .018) / .070, 0., 1.)
    # A quick attack and a slow return keep simultaneous footfalls intelligible.
    envelope = np.zeros(len(target)+1, np.float32)
    intensity = 0.
    attack, release = (math.exp(-block / (RATE*t)) for t in (.006, .165))
    for i, value in enumerate(target):
        alpha = attack if value > intensity else release
        intensity = value + (intensity - value)*alpha
        envelope[i+1] = intensity
    return expand(.442 * np.power(10., -.105 * envelope), block)


def limit(bus):
    """Linked stereo peak control, anticipating transients without moving the sync."""
    block = 80
    peaks = np.max(np.abs(bus).reshape(-1, block*2), axis=1)
    gain = np.minimum(1., 10**(LIMITER_CEILING/20) / np.maximum(1.e-8, peaks))
    if np.min(gain) >= 1:
        return 0.
    attack, release = (math.exp(-block / (RATE*t)) for t in (.0028, .092))
    for i in range(len(gain)-2, -1, -1):
        gain[i] = min(gain[i], 1 - attack*(1-gain[i+1]))
    for i in range(1, len(gain)):
        gain[i] = min(gain[i], 1 - release*(1-gain[i-1]))
    edges = np.minimum(np.r_[gain[0], gain], np.r_[gain, gain[-1]])
    bus *= expand(edges, block)
    return -20 * math.log10(float(gain.min()))


def master(bus):
    front, back = min(len(bus)//3, 384), min(len(bus)//2, 4128)
    bus[:front] *= np.sin(np.linspace(0, np.pi/2, front))[:, None]**2
    bus[-back:] *= np.cos(np.linspace(0, np.pi/2, back))[:, None]**2
    if not np.isfinite(bus).all() or not np.max(np.abs(bus)) > 0:
        raise ValueError("Empty or invalid mix")
    level, peak = measure(bus)
    # The 400 ms gate cannot classify a very short test. Set a safe peak instead.
    change = TARGET - level if level > -69.9 else -4.0 - peak
    bus *= np.float32(10**(min(15., change)/20))
    reduction = limit(bus)
    # TPDF dither with a fixed seed, and digital silence at the cut itself.
    rng = np.random.default_rng(18060)
    dither = rng.random(bus.shape, dtype=np.float32) - rng.random(bus.shape, dtype=np.float32)
    pcm = np.rint(bus*32767 + dither).astype("<i2")
    pcm[0] = pcm[-1] = 0
    final, tp = measure(pcm.astype(np.float32)/32768)
    if tp > TRUE_PEAK:
        pcm = np.rint(pcm * (10**((TRUE_PEAK - .2 - tp)/20))).astype("<i2")
        final, tp = measure(pcm.astype(np.float32)/32768)
    if tp > TRUE_PEAK or not np.any(pcm):
        raise ValueError("True-peak or silence check failed")
    print(f"Input {level:.1f} LUFS {peak:.1f} dBTP. Peak reduction {reduction:.2f} dB.")
    print(f"PCM16 {final:.1f} LUFS {tp:.1f} dBTP.")
    return pcm


def write_wav(out, pcm):
    name = Path(out)
    if name.suffix.lower() != ".wav":
        raise ValueError("Use a .wav output path")
    name.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=name.parent, prefix="duet-", suffix=".wav", delete=False) as tmp:
        path = Path(tmp.name)
    try:
        with wave.open(str(path), "wb") as stream:
            stream.setparams((2, 2, RATE, len(pcm), "NONE", "not compressed"))
            stream.writeframes(pcm.tobytes())
        with wave.open(str(path), "rb") as check:
            if check.getparams()[:4] != (2, 2, RATE, len(pcm)):
                raise ValueError("Unexpected output format")
        path.replace(name)
    finally:
        path.unlink(missing_ok=True)


def mix(app, take, out, frames):
    if frames <= 0:
        raise ValueError("Use a positive frame count")
    commands, notes, end = read_take(take)
    print(f"Take ends at frame {end}. Music cues recorded {len(notes)}. Score {SCORE} at 180 BPM.")
    with ZipFile(game_jar(app)) as bank:
        stem, stats = effects(bank, commands, frames)
        music = score(bank, len(stem))
    played, muted, cut, variants, left, right = stats
    print(f"Effects {played} audible, {muted} cancelled within frame, {cut} shortened, {variants} versions.")
    print(f"Per-voice channel advantage excluding UI and score: left {left:.2f} dB, right {right:.2f} dB.")
    music *= music_envelope(stem)
    music += stem
    pcm = master(music)
    write_wav(out, pcm)
    print(f"{frames} frames, {len(pcm)} stereo samples, {len(pcm)/RATE:.6f} s at {RATE} Hz.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--app", type=Path, required=True)
    parser.add_argument("--take", type=Path, required=True)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--frames", type=int, default=3600)
    args = parser.parse_args()
    try:
        mix(args.app, args.take, args.out, args.frames)
    except (OSError, RuntimeError, ValueError, KeyError) as error:
        print(error, file=sys.stderr)
        sys.exit(1)

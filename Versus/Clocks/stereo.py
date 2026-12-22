"""Reconstruct the two stereo stems from the game's play calls without an audio device."""

import csv
from functools import lru_cache
import math
from pathlib import Path
import re
import subprocess
import sys
import wave

import numpy as np


RATE = 44100
PCM = ["-f", "f32le", "-ar", str(RATE), "-ac", "2"]
FRAME = RATE // 60


def ffmpeg(args, pcm=None):
    result = subprocess.run(["ffmpeg", "-hide_banner", "-nostats", *args],
                            input=pcm, capture_output=True)
    if result.returncode:
        raise RuntimeError(result.stderr.decode(errors="replace"))
    return result


@lru_cache(maxsize=256)
def sample(path, pitch):
    with wave.open(str(path), "rb") as stream:
        if (stream.getnchannels(), stream.getsampwidth(), stream.getframerate()) != (1, 2, RATE):
            raise ValueError(f"Expected 44.1 kHz mono PCM16 in {path}")
        raw = stream.readframes(stream.getnframes())
    x = np.frombuffer(raw, dtype="<i2") / np.float32(32768)
    if pitch == 1:
        return x
    idx = np.arange(0, len(x) - 1, pitch)
    return np.interp(idx, np.arange(len(x)), x).astype(np.float32)


@lru_cache(maxsize=1)
def loop(path):
    raw = ffmpeg(["-v", "error", "-i", str(path), *PCM, "-"]).stdout
    return np.frombuffer(raw, dtype="<f4").reshape(-1, 2)


def measure(mix):
    args = [*PCM, "-i", "-", "-af", "ebur128=peak=true:framelog=quiet", "-f", "null", "-"]
    report = ffmpeg(args, mix.astype("<f4", copy=False).tobytes()).stderr.decode(errors="replace")
    loudness = re.search(r"I:\s+(-?[\d.]+) LUFS", report)
    peak = re.search(r"Peak:\s+(-?[\d.]+) dBFS", report)
    if not loudness or not peak:
        raise RuntimeError(report)
    return float(loudness[1]), float(peak[1])


def separation(stem, lane):
    # Ignore centred menu sounds and music when comparing the two game stems.
    energy = [np.dot(stem[:, j], stem[:, j]) for j in range(2)]
    return 10 * math.log10(float(energy[lane]) / float(energy[1-lane]))


def process(folder, music, plays):
    bank = folder / "audio"
    n = max(at + len(sample(bank / (asset + ".wav"), pitch)) for at, _, asset, _, pitch, _ in plays)
    p1, p2, ui = (np.zeros((n, 2), dtype=np.float32) for _ in range(3))
    stems = (p1, p2, ui)
    for at, lane, asset, gain, pitch, pan in plays:
        x = sample(bank / (asset + ".wav"), pitch)
        if lane not in (-1, 0, 1) or not (-1 <= pan <= 1):
            raise ValueError(f"Bad lane or pan in {asset}")
        angle = (1 + pan) * math.pi / 4
        gains = np.array([math.cos(angle) * gain, math.sin(angle) * gain], np.float32)
        stems[lane][at:at+len(x)] += x[:, None] * gains
    left, right = separation(p1, 0), separation(p2, 1)
    if not (left > 0 and right > 0):
        raise AssertionError(f"Channel assignment failed {left}, {right}")
    effects = p1 + p2 + ui
    bed = loop(bank / (music + ".ogg"))
    if len(bed) < n:
        bed = np.tile(bed, (math.ceil(n / len(bed)), 1))
    # Steady music gain, including during the start transient. No limiting,
    # normalization or output clipping before the true-peak measurement.
    full = measure(effects + bed[:n] * .70)
    default = measure(effects * .85 + bed[:n] * (.70 * .65))
    return (len(plays), round(left, 5), round(right, 5), *full, *default)


def main(folder):
    groups = {}
    with (folder / "mix.tsv").open(encoding="utf-8", newline="") as source:
        for row in csv.reader(source, delimiter="\t"):
            key, music, frame, side, asset, gain, pitch, pan = row
            if not (re.fullmatch("[a-z_0-9]+", asset) and re.fullmatch("[a-z]+", music)):
                raise ValueError("Unknown audio resource")
            groups.setdefault((key, music), []).append(
                (int(frame) * FRAME, int(side), asset, float(gain), float(pitch), float(pan)))
    if len(groups) != 573:
        raise AssertionError(f"Incomplete input with {len(groups)} scenarios")
    rows = []
    with (folder / "Stereo.csv").open("x", encoding="utf-8", newline="") as output:
        writer = csv.writer(output)
        writer.writerow("course left right rate music voices p1_db p2_db full_lufs full_tp default_lufs default_tp".split())
        for (name, music), calls in groups.items():
            world, level, left, right, rate = name.split("-")
            values = process(folder, music, calls)
            row = (world + "-" + level, left, right, rate, music, *values)
            rows.append(row)
            writer.writerow(row)
            if len(rows) % 30 == 0:
                output.flush()
                print(f"{len(rows)} / {len(groups)} mixed", flush=True)
    for rate in ("normal", "double", "burst", "stall"):
        subset = [r for r in rows if r[3] == rate]
        print(rate, "mixes", len(subset), "voices", sum(r[5] for r in subset),
              "min lane dB", min(min(r[6], r[7]) for r in subset),
              "highest dBTP full", max(r[9] for r in subset), "default", max(r[11] for r in subset))
    if max(max(r[9], r[11]) for r in rows) >= 0:
        raise AssertionError("At least one modelled mix reached full scale")


if __name__ == "__main__":
    main(Path(sys.argv[1]))

"""Run after DuetCheck, mix.py and optional AAC encoding. Never opens audio hardware."""

import argparse
from pathlib import Path
from zipfile import ZipFile
import math
import subprocess
import wave

import numpy as np

import mix


def require(ok, message):
    if not ok:
        raise AssertionError(message)


def fixture(bank, directory):
    voices, notes, end = mix.read_take(directory / "markers")
    require(end == 12 and not notes and len(voices) == 4, "Bad fixture")
    # Include a trailing test frame. At a film boundary the master fade replaces
    # individual release envelopes, so probe each stop inside the timeline.
    stem, stats = mix.effects(bank, voices, end+1)
    require(stats[:4] == [3, 1, 3, 3], "Same-frame cancellation or stop routing")
    frames = stem.reshape((end+1, mix.FRAME, 2))
    for i in range(0, end+1, 4):
        require(not np.any(frames[i:i+2]), f"Voice outside its range at frame {i}")
    for start, lane, level, pitch in ((2, 0, .75, .978), (6, 1, .50, 1.022), (10, 0, .25, 1.)):
        part = frames[start:start+2].reshape(-1, 2)
        require(np.any(part[:80]) and np.max(np.abs(part[-1])) < .00001, "Attack or release")
        ratio = float(np.linalg.norm(part[:,lane]) / np.linalg.norm(part[:,1-lane]))
        require(abs(ratio - (math.sqrt(2)+1 if start != 10 else 1)) < .0001, "Incorrect pan")
        source = mix.effect(bank, "port_grapple", pitch)
        full = np.linalg.norm(part[:mix.FRAME], axis=1)
        require(np.allclose(full, np.abs(source[:mix.FRAME])*level, atol=2e-6), "Gain or start offset")
    slow, fast = (mix.effect(bank, "port_grapple", pitch) for pitch in (.978, 1.022))
    require(abs(len(slow)*.978 - len(fast)*1.022) < 1.1, "Pitch ratio")
    print("PASS sample placement, gain, pitch, stereo, same-frame stop/play and soft stop")


def pcm(path, frames):
    with wave.open(str(path), "rb") as f:
        require(f.getparams()[:4] == (2, 2, mix.RATE, frames * mix.FRAME), "Expected stereo 48k PCM16")
        x = np.frombuffer(f.readframes(f.getnframes()), dtype="<i2").reshape(-1, 2)
    require(len(x) == frames * mix.FRAME and not np.any(x[[0, -1]]), "Wave length or ends")
    require(np.max(np.abs(x.astype(np.int32))) < 32767, "Clipped samples")
    source = x.astype(np.float32) / 32768
    level, peak = mix.measure(source)
    require(peak <= mix.TRUE_PEAK and peak > -12, f"PCM true peak {peak}")
    if frames >= 60:
        require(abs(level - mix.TARGET) < 1., f"PCM loudness {level}")
    # Score should not drop out at a stage transition or transport stop.
    rms = np.sqrt(np.mean(source.reshape(frames, -1)**2, axis=1))
    require(rms.min() > .0005, "Silent edit boundary")
    print(f"PASS PCM {len(x)} samples, {len(x) / mix.RATE:.6f} seconds, {level:.1f} LUFS, {peak:.1f} dBTP")


def encoded(path, frames):
    raw = mix.ffmpeg(["-i", str(path), "-vn", *mix.PCM, "pipe:1"], b"").stdout
    x = np.frombuffer(raw, dtype="<f4").reshape(-1, 2)
    level, peak = mix.measure(x)
    require(peak < 0, f"Encoded source clips ({peak:.1f} dBTP)")
    duration = float(subprocess.check_output([
        "ffprobe", "-v", "error", "-select_streams", "a:0", "-show_entries", "stream=duration",
        "-of", "csv=p=0", str(path)]).decode().strip())
    require(abs(duration-frames/mix.FPS) <= .5/mix.RATE, "Incorrect encoded duration")
    print(f"PASS encoded {duration:.6f} seconds, {level:.1f} LUFS, {peak:.1f} dBTP")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--app", type=Path, required=True)
    parser.add_argument("--fixture", type=Path, help="Only for the take created by DuetCheck.java")
    parser.add_argument("--wav", type=Path, required=True)
    parser.add_argument("--encoded", type=Path, help="Optional final video or AAC file")
    parser.add_argument("--frames", type=int, default=3600)
    args = parser.parse_args()
    if args.fixture:
        with ZipFile(mix.game_jar(args.app)) as bank:
            fixture(bank, args.fixture)
    pcm(args.wav, args.frames)
    if args.encoded:
        encoded(args.encoded, args.frames)

"""Read-only checks against the unpacked CUTLINE replay page."""
import argparse
import csv
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess

HERE = Path(__file__).resolve().parent
RACES_HASH = '5582b4c7158be2a694874dc6ea07fc7b733b7c1f42b1b65a00f383eb5308aa22'


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def read_rows(name):
    with (HERE / name).open(encoding='utf-8', newline='') as f:
        return list(csv.DictReader(f))


def digest(file):
    return hashlib.sha256(file.read_bytes()).hexdigest()


def data(file, assignment):
    source = file.read_text(encoding='utf-8').split(assignment, 1)[1]
    return json.JSONDecoder().raw_decode(source.lstrip())[0]


def read_inputs(file):
    rows = []
    with file.open(encoding='utf-8-sig', newline='') as f:
        reader = csv.reader(f)
        heading = 'frame,dx,dy,W,A,S,D,space,shift,C,E,Q,left,right'
        if file.stem.endswith('-keys'):
            heading += ',lookLeft,lookRight'
        require(next(reader) == heading.split(','), file.name)
        for index, row in enumerate(reader):
            frame, dx, dy, *bits = map(int, row)
            require(index == frame and set(bits) <= {0, 1}, file.name)
            rows.append([dx, dy, sum(bit << i for i, bit in enumerate(bits))])
    return rows


def frame_at(tick):
    return (tick + 1) // 2


def ms(tick):
    return (1000 * tick + 60) // 120


def decode_clock(file, frame=None):
    cmd = ['ffmpeg', '-nostdin', '-v', 'error', '-xerror', '-threads', '1',
           '-filter_threads', '1']
    if frame is not None:
        # Seek to the leading PTS of the frame containing the UI target.
        cmd += ['-ss', f'{frame / 60:.6f}']
    cmd += ['-i', str(file), '-map', '0:v:0', '-an', '-vf',
            'crop=112:18:26:20,format=gray', '-fps_mode', 'passthrough',
            '-threads', '1', '-pix_fmt', 'gray']
    if frame is not None:
        cmd += ['-frames:v', '1']
    raw = subprocess.check_output(cmd + ['-f', 'rawvideo', '-'])
    return np.frombuffer(raw, np.uint8).reshape(-1, 18, 112)


def read_clock(raw):
    # Compare each digit to the corresponding glyphs from the 720p source.
    def contrast(a):
        return np.clip((a.astype(np.float32) - 70) / 130, 0, 1).reshape(len(a), -1)

    glyphs = {}
    for row in read_rows('clock.csv'):
        key = (int(row['x']), int(row['ms_weight']))
        samples = bytes.fromhex(row['luma_12x17_hex'])
        glyphs.setdefault(key, []).append(np.frombuffer(samples, np.uint8))

    raw = np.pad(raw, ((0, 0), (0, 0), (0, 1)), mode='edge')
    result = np.zeros(len(raw), dtype=np.int32)
    for (x, weight), bank in glyphs.items():
        ref = contrast(np.stack(bank))
        costs = []
        for start in range(x - 27, x - 24):
            obs = contrast(raw[:, :17, start:start + 12])
            costs.append((obs * obs).sum(1)[:, None] + (ref * ref).sum(1)
                         - 2 * (obs @ ref.T))
        result += weight * np.argmin(np.minimum.reduce(costs), axis=1).astype(np.int32)
    return result


def inspect(file, ticks, frames):
    raw = decode_clock(file)
    require(len(raw) == frame_at(ticks) + 1, f'{file.name} decoded frame count')
    expected = ms(np.minimum(np.arange(len(raw)) * 2, ticks))
    bad = np.flatnonzero(read_clock(raw) != expected)
    require(not len(bad), f'{file.name} clock mismatch at frames {bad[:8]}')
    for frame in sorted(frames):
        if frame:
            seek = decode_clock(file, frame)
            require(np.array_equal(seek[0], raw[frame]), f'{file.name} seek {frame}')


def run(root, decode):
    races_file = root / 'assets/races.js'
    require(digest(races_file) == RACES_HASH, 'Different race data')
    races = data(races_file, 'window.RACES=')
    tips = data(root / 'assets/study.js', 'window.TIPS=')
    js = (root / 'assets/player.js').read_text(encoding='utf-8')
    js = re.sub(r'\s+', '', re.sub(r'//[^\n]*', '', js))
    require('functionframeAt(q){returnMath.ceil(q/2);}' in js, 'Frame mapping changed')
    require('clip.currentTime=(frameAt(tick)+.04)/60;' in js, 'Seek offset changed')
    films, samples = read_rows('summary.csv'), read_rows('samples.csv')
    require(len(films) == 24 and len(samples) == 264, 'Incomplete evidence')
    require({s['id'] for s in films} == set(races) == set(tips), 'Route list mismatch')

    for row in films:
        key = row['id']
        file = root / 'video' / (key + '.mp4')
        require(digest(file) == row['sha256'], f'{key} video changed')
        race = races[key]
        n = race['ticks']
        count = frame_at(n) + 1
        inputs = read_inputs(root / 'frames' / (key + '.csv'))
        require(inputs == race['input'] and len(inputs) == count - 1, key + ' inputs')
        require(len(race['pos']) == n + 1 and count == int(row['frames']), key + ' clock')
        require(tips[key]['tick'] == int(row['drill_tick']), key + ' drill')
        for q in range(n + 1):
            i = frame_at(q)
            require(0 <= i < count and 2 * i - 2 < q <= min(2 * i, n), key + ' mapping')

        frames = set()
        for s in samples:
            if s['id'] != key:
                continue
            q = int(s['requested_tick'])
            i = frame_at(q)
            tick = min(2 * i, n)
            cmd = inputs[(q - 1) // 2] if q else [0, 0, 0]
            require(cmd == [int(s[k]) for k in ('dx', 'dy', 'mask')], key + ' buttons')
            require(int(s['frame']) == i and int(s['video_tick']) == tick, key + ' sample')
            require(i <= 60 * float(s['seek_s']) < i + 1, key + ' timestamp')
            require(ms(tick) == int(s['decoded_hud_ms']) == int(s['expected_hud_ms']),
                    key + ' HUD')
            frames.add(i)
        require(0 in frames and len(frames) - 1 == int(row['seeks']), key + ' seek count')
        if decode:
            inspect(file, n, frames)
        print(key, count, 'frames verified' if decode else 'frames matched by file hash',
              flush=True)
    print('PASS', len(films), 'films,', len(samples), 'samples')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('page', type=Path, help='Folder containing assets, frames and video')
    parser.add_argument('--decode', action='store_true', help='Use FFmpeg and NumPy to check every HUD clock')
    args = parser.parse_args()
    if args.decode:
        os.environ['OPENBLAS_NUM_THREADS'] = os.environ['OMP_NUM_THREADS'] = '1'
        import numpy as np
    run(args.page, args.decode)

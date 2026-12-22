"""Read-only verification of the classroom film. No display or audio output."""
import csv
import hashlib
import json
from pathlib import Path
import re
from subprocess import run
from sys import argv
import wave


def check(ok, reason):
    if not ok:
        raise ValueError(reason)


def probe(path, *options):
    command = ['ffprobe', '-v', 'error', '-threads', '2', *options, '-of', 'json', str(path)]
    return json.loads(run(command, check=True, capture_output=True).stdout)


def audio_levels(path):
    command = ['ffmpeg', '-nostdin', '-hide_banner', '-nostats', '-threads', '2',
               '-filter_threads', '1', '-i', str(path), '-map', '0:a:0', '-vn',
               '-af', 'ebur128=peak=true:framelog=quiet', '-f', 'null', '-']
    report = run(command, check=True, capture_output=True).stderr.decode(errors='replace')
    level = float(re.search(r'I:\s+(-?[\d.]+) LUFS', report)[1])
    peak = float(re.search(r'Peak:\s+(-?[\d.]+) dBFS', report)[1])
    check(-18 <= level <= -14 and peak <= -1, 'Check loudness and peak headroom')
    print(f'AAC  {level:.1f} LUFS  {peak:.1f} dBTP')


def check_capture(base):
    with (base / 'frames.csv').open(encoding='utf-8') as stream:
        frames = list(csv.DictReader(stream))
    check(len(frames) == 3600, 'Frame log length')
    check(all(i == int(row['frame']) for i, row in enumerate(frames)), 'Frame numbering')
    check([frames[i]['tick'] for i in (2025, 2071, 2087, 2360, 2430, 2434, 2612, 3556)] ==
          ['1988', '1989', '1997', '2208', '2209', '2213', '2391', '2391'], 'Flight timing')
    edits = [(79, 75), (65, 61), (123, 85), (133, 95)]
    for i, pair in enumerate(edits):
        change = 2770 + 180 * i
        for j, expected in ((change - 1, (-1, -1)), (change, pair)):
            check((int(frames[j]['walk']), int(frames[j]['broken'])) == expected, 'Walking distances')
    with (base / 'events.csv').open(encoding='utf-8') as stream:
        cues = list(csv.DictReader(stream))
    with (base / 'master.tsv').open(encoding='utf-8') as stream:
        timeline = list(csv.reader(stream, delimiter='\t'))
    check(timeline[0][:3] == ['0', 'beat', 'middle'] and timeline[-1][:2] == ['3600', 'end'],
          'Audio timeline duration')
    sounds = [(int(e[0]), e[2], e[3]) for e in timeline if e[1] == 'fx' and e[2] not in ('confirm','ui','ready')]
    check(len(sounds) == len(cues) == 73, 'Game cue count')
    check(sounds == [(int(e['frame']), e['asset'], e['gain']) for e in cues], 'Cue synchronisation')
    for f, tick, name in [(990,137,'5-373'),(1350,325,'5-732'),(1710,1523,'3-992'),(2430,2209,'3-321')]:
        check(any(e['map'] == name and e['event'] == 'SEAL' and int(e['frame']) == f and int(e['tick']) == tick
                  for e in cues), 'A target seal is missing')
    with wave.open(str(base / 'master.wav'), 'rb') as wav:
        check(wav.getnframes() == 2646000 and wav.getframerate() == 44100 and wav.getnchannels() == 2,
              'PCM format')
    print('Capture  4 seal hits checked  73 game cues matched  4 one-tile edits verified')


def compare_masters(path, folder, chapters):
    """Check encoded pictures and audio against the source in the capture directory."""
    import numpy as np

    def decode(*args, data=None):
        command = ['ffmpeg', '-nostdin', '-v', 'error', '-threads', '2', '-filter_threads', '1',
                   *args, '-threads', '1', '-']
        return run(command, check=True, input=data, capture_output=True).stdout

    pictures = sorted((folder / 'stills').glob('*.png'))
    ids = [int(p.stem) for p in pictures]
    check(len(ids) == 70, 'Proof image count')
    select = 'select=' + '+'.join(f'eq(n\\,{i})' for i in ids)
    scale = 'scale=640:360:flags=area'
    raw = ['-fps_mode', 'passthrough', '-pix_fmt', 'rgb24', '-f', 'rawvideo']
    data = decode('-i', str(path), '-an', '-vf', f'{select},{scale}:in_color_matrix=bt709', *raw)
    decoded = np.frombuffer(data, dtype=np.uint8).reshape(len(ids), 360, 640, 3)
    difference = []
    for start in range(0, len(ids), 7):
        batch = pictures[start:start + 7]
        data = decode('-f', 'image2pipe', '-c:v', 'png', '-i', 'pipe:0', '-vf', scale, *raw,
                      data=b''.join(p.read_bytes() for p in batch))
        reference = np.frombuffer(data, dtype=np.uint8).reshape(len(batch), 360, 640, 3)
        error = decoded[start:start + len(batch)].astype(np.float32) - reference
        difference.extend(np.abs(error).mean(axis=(1,2,3)))
    peak = int(np.argmax(difference))
    print(f'Pictures  {len(ids)} frames  mean absolute RGB error {np.mean(difference):.3f}/255  '
          f'worst {difference[peak]:.3f}/255 at frame {ids[peak]}')
    check(max(difference) < 6., 'Review compression artefacts')
    with wave.open(str(folder / 'master.wav'), 'rb') as wav:
        reference = np.frombuffer(wav.readframes(wav.getnframes()), dtype='<i2').reshape(-1,2) / 32768.
    data = decode('-i', str(path), '-vn', '-map', '0:a:0', '-f', 'f32le')
    sound = np.frombuffer(data, dtype='<f4').reshape(-1,2)
    check(0 <= len(sound) - len(reference) <= 1024, 'AAC sample count')
    sound = sound[:len(reference)]
    check(np.abs(sound).max() < 1 and np.abs(sound[:,0] - sound[:,1]).mean() > 0.0001, 'Stereo separation')
    agreement = []
    for start, stop in zip(chapters, chapters[1:] + [3600]):
        for channel in (0,1):
            samples = slice(start * 735, stop * 735)
            agreement.append(np.corrcoef(sound[samples,channel], reference[samples,channel])[0,1])
    print(f'Audio  minimum chapter and channel correlation {min(agreement):.6f}')
    check(all(v > .95 for v in agreement), 'AAC alignment or signal quality')


def verify(path):
    size = path.stat().st_size
    check(size < 65_000_000, 'Encode exceeds 65 MB')
    info = probe(path, '-show_streams', '-show_format', '-show_chapters')
    video, = [s for s in info['streams'] if s['codec_type'] == 'video']
    audio, = [s for s in info['streams'] if s['codec_type'] == 'audio']
    check((video['codec_name'], video['width'], video['height'], video['pix_fmt'], video['avg_frame_rate']) ==
          ('h264', 1920, 1080, 'yuv420p', '60/1'), 'Video format')
    check(video.get('color_range') == 'tv' and all(video.get(k) == 'bt709' for k in
          ('color_space', 'color_transfer', 'color_primaries')), 'Video colour metadata')
    check((audio['codec_name'], audio['channels'], audio['sample_rate']) == ('aac', 2, '44100'), 'Audio format')
    for track in (video, audio, info['format']):
        check(abs(float(track['duration']) - 60) < .001 and abs(float(track['start_time'])) < .001, 'AV sync')
    print(f'H.264  1920x1080  yuv420p  BT.709  60.000 s  {size:,} bytes')
    print('AAC  stereo  44.1 kHz  60.000 s')
    chapters = [round(float(row['start_time']) * 60) for row in info['chapters']]
    check(chapters == [0,180,720,1080,1440,1800,2070,2700,3420], 'Chapter offsets')
    check(all(c['tags'].get('title') for c in info['chapters']), 'Chapter titles')
    frames = probe(path, '-select_streams', 'v:0', '-show_entries', 'frame=pts_time,key_frame')['frames']
    check(len(frames) == 3600 and all(abs(float(v['pts_time']) - i / 60) < .000001 for i, v in enumerate(frames)),
          'Frame timestamps or frame count')
    check(all(frames[i]['key_frame'] for i in chapters + [2880,3060,3240]), 'Cut alignment')
    print('Decoded  3,600 frames at 60 fps  9 chapters  12 indexed cuts')
    audio_levels(path)
    if (path.parent / 'capture' / 'frames.csv').is_file():
        check_capture(path.parent / 'capture')
        compare_masters(path, path.parent / 'capture', chapters)
    with path.open('rb') as stream:
        digest = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1 << 20), b''):
            digest.update(chunk)
    print('SHA256', digest.hexdigest())


if __name__ == '__main__':
    if len(argv) != 2:
        raise SystemExit('Usage: python Verify.py No-Footpath.mp4')
    verify(Path(argv[1]))

"""Shared FFmpeg I/O for offline rendering. No sound device is opened."""

import re
from subprocess import run


RATE = 44_100
PCM = ['-f', 'f32le', '-ar', str(RATE), '-ac', '2']


def ffmpeg(args, audio=None):
    data = None if audio is None else audio.astype('<f4', copy=False).tobytes()
    cmd = ['ffmpeg', '-hide_banner', '-nostats', '-nostdin', '-threads', '2',
           '-filter_threads', '1', *args]
    result = run(cmd, input=data, capture_output=True)
    if result.returncode:
        raise RuntimeError(result.stderr.decode(errors='replace'))
    return result


def measure(audio):
    """Integrated loudness in LUFS and intersample true peak in dBTP."""
    args = [*PCM, '-i', '-', '-af', 'ebur128=peak=true:framelog=quiet', '-f', 'null', '-']
    report = ffmpeg(args, audio).stderr.decode(errors='replace')
    loudness = re.search(r'I:\s+(-?(?:[\d.]+|inf)) LUFS', report)
    maximum = re.search(r'Peak:\s+(-?(?:[\d.]+|inf)) dBFS', report)
    if not loudness or not maximum:
        raise RuntimeError(report)
    return float(loudness[1]), float(maximum[1])

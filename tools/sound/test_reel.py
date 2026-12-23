"""Silent alignment, level and transition checks for reel.py."""

import tempfile
import unittest
import wave
from pathlib import Path

import numpy as np

from reel import FRAME, RATE, Cue, export, master, mix_timeline, read_timeline


def write_pcm(path, samples):
    pcm = np.asarray(samples, dtype='<i2')
    with wave.open(str(path), 'wb') as dest:
        dest.setparams((pcm.shape[1], 2, RATE, len(pcm), 'NONE', 'not compressed'))
        dest.writeframes(pcm.tobytes())


def event(frame, kind, asset='-', gain=1., offset=0.):
    return Cue(frame, kind, asset, gain, offset)


class ReelTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory(prefix='.render-', dir=Path(__file__).resolve().parent)
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.assets = self.root / 'audio'
        self.assets.mkdir()
        self.timeline = self.root / 'timeline.tsv'
        self.output = self.root / 'preview.wav'
        write_pcm(self.assets / 'left.wav', np.tile([8192, 0], (2 * FRAME, 1)))
        write_pcm(self.assets / 'right.wav', np.tile([0, 8192], (2 * FRAME, 1)))
        write_pcm(self.assets / 'marker.wav', np.array([[16384], [-8192], [0]]))

    def test_bom_sort_and_same_frame_effects(self):
        self.timeline.write_bytes((
            '\ufeff7\tend\t-\t0\t0\r\n'
            '3\tfx\tmarker\t0.25\t0\r\n'
            '3\tfx\tmarker\t0.75\t0\r\n').encode())
        export(self.timeline, self.output, self.assets, 0, 0, 0, None)
        with wave.open(str(self.output), 'rb') as src:
            self.assertEqual(src.getnchannels(), 2)
            self.assertEqual(src.getframerate(), RATE)
            self.assertEqual(src.getnframes(), 7 * FRAME)
            pcm = np.frombuffer(src.readframes(7 * FRAME), dtype='<i2').reshape(-1, 2)
        self.assertEqual(np.count_nonzero(pcm), 4)
        np.testing.assert_array_equal(pcm[3 * FRAME], [16384, 16384])
        np.testing.assert_array_equal(pcm[3 * FRAME + 1], [-8192, -8192])

    def test_stereo_cues_and_bad_pan(self):
        self.timeline.write_text('0\tfx\tmarker\t1\t0\t-.75\n1\tfx\tmarker\t1\t0\t.75\n'
                                 '2\tend\t-\t0\t0\n', encoding='utf-8')
        mix = mix_timeline(read_timeline(self.timeline), self.assets, fade=0)
        self.assertGreater(mix[0, 0], mix[0, 1])
        np.testing.assert_array_equal(mix[0], mix[FRAME, ::-1])
        self.assertAlmostEqual(float(np.sum(mix[0] ** 2)), .5)
        for val in ('-1.1', '1.01', 'nan', '0\t0'):
            self.timeline.write_text(f'0\tfx\tmarker\t1\t0\t{val}\n2\tend\t-\t0\t0\n')
            with self.assertRaises(ValueError):
                read_timeline(self.timeline)

    def test_crossfade_and_loop(self):
        events = [event(0, 'beat', 'left'), event(4, 'beat', 'right'), event(12, 'end')]
        mix = mix_timeline(events, self.assets, crossfade=3, fade=0)
        np.testing.assert_allclose(mix[:4 * FRAME, 0], .25)
        np.testing.assert_allclose(mix[7 * FRAME:, 1], .25)
        np.testing.assert_allclose(np.sum(mix ** 2, axis=1), .0625, atol=1e-7)
        self.assertEqual(len(mix), 12 * FRAME)

    def test_cut_is_music_only_and_last_frame_is_exclusive(self):
        events = [event(0, 'beat', 'left'), event(2, 'cut'), event(4, 'fx', 'marker'),
                  event(5, 'fx', 'right'), event(6, 'end')]
        mix = mix_timeline(events, self.assets, cut_fade=1, fade=0)
        self.assertTrue(np.all(mix[3 * FRAME:4 * FRAME] == 0))
        np.testing.assert_array_equal(mix[4 * FRAME], [.5, .5])
        np.testing.assert_array_equal(mix[-1], [0, .25])

    def test_offset_and_end_fade(self):
        pcm = np.zeros((2 * FRAME, 1))
        pcm[FRAME + 121] = 8192
        write_pcm(self.assets / 'offset.wav', pcm)
        events = [event(0, 'beat', 'left'), event(0, 'fx', 'offset', 1, FRAME / RATE),
                  event(10, 'end')]
        mix = mix_timeline(events, self.assets, fade=2)
        self.assertAlmostEqual(float(mix[121, 1]), .25)
        self.assertAlmostEqual(float(mix[8 * FRAME, 0]), .25)
        self.assertAlmostEqual(float(mix[-1, 0]), 0.)

    def test_dense_overlaps_and_short_controls(self):
        events = [event(0, 'beat', 'left'), event(1, 'beat', 'right'),
                  event(2, 'beat', 'left'), event(2, 'cut'),
                  event(3, 'beat', 'right'), event(5, 'end')]
        mix = mix_timeline(events, self.assets, fade=0)
        self.assertEqual(mix.shape, (5 * FRAME, 2))
        self.assertTrue(np.max(np.abs(mix)) <= .25)
        self.assertAlmostEqual(float(mix[3 * FRAME, 1]), .25)

    def test_invalid_timeline(self):
        end = '4\tend\t-\t0\t0\n'
        for text in ('', end + end, '0\tend\t-\t0\t0\n',
                     '4\tfx\tmarker\t1\t0\n' + end,
                     '2\tfx\tmarker\tnan\t0\n' + end,
                     '2\tfx\tmarker\t1\t-1\n' + end,
                     '0\tfx\t../marker\t1\t0\n' + end,
                     'bad\trow\n' + end):
            with self.subTest(text=text):
                self.timeline.write_text(text, encoding='utf-8')
                with self.assertRaises(ValueError):
                    read_timeline(self.timeline)

    def test_limiter_does_not_shift_a_transient(self):
        mix = np.zeros((RATE, 2), dtype=np.float32)
        mix[19 * FRAME] = 9
        pcm = master(mix, -16.)
        self.assertEqual(np.argmax(np.abs(pcm[:, 0])), 19 * FRAME)
        self.assertLess(np.max(np.abs(pcm)), 27000)
        self.assertEqual(pcm.shape, mix.shape)

    def test_silent_edit(self):
        pcm = master(np.zeros((FRAME, 2), dtype=np.float32), -16.)
        self.assertFalse(np.any(pcm))


if __name__ == '__main__':
    unittest.main()

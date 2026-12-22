# CUTLINE · 竞速录像核验 / Replay media checks

**24 段录像均通过。** 每帧的游戏主计时都与对应物理步一致。按单步暂停时，网页显示包含该动作的第一帧。页面上的按键、路线和计时仍取所选物理步。

**All 24 films passed.** Every on-screen race clock matched its physics step. Pausing selects the first video frame containing the action. The page keeps the controls, route and timer at the requested step.

| 核验项 / Check | 实测 / Measured |
|---|---|
| 影像 / Picture | H.264 High · 832×468 · 60 fps · 30,006 frames · 0 clock mismatches |
| 定位 / Seeking | 59,981 tick positions · 264 sample rows · 192 distinct nonzero seeks · 0 misses |
| 输入与回放 / Controls and replay | 29,982 input rows · 763 presses · 1,023 matched event cues |
| 音轨 / Audio | AAC-LC · stereo · 44.1 kHz · 72 comparison windows · 0 samples of peak lag |

## 单步与画面 / How steps map to frames

令 q 为所选物理步，N 为终点步数。帧号从 0 开始。初始帧为第 0 步，定位帧为 `ceil(q / 2)`，画面中的步数为 `min(2 × frame, N)`。24 个练习点中有 22 个位于奇数步，此时画面计时会多一个物理步，约 8.33 毫秒。7 条在奇数步结束的录像有独立终点帧，准确显示完赛时间。

The simulation runs at 120 Hz. Frame zero is the start. For requested tick q and finish tick N, seek to `ceil(q / 2)`. The film shows `min(2 × frame, N)`. For example, the 1-1 drill selects tick 313 and frame 157 shows tick 314. At the 2-2 finish, frame 700 shows exactly tick 1399. All seven odd-tick finishes have their own final frame.

## 证据与复查 / Evidence and reproduction

- [summary.csv](summary.csv) lists per-film timing, audio, drill, size and SHA-256 results. Stream duration labels differ from packet totals by less than 0.7 ms. Packet timestamps were continuous.
- [samples.csv](samples.csv) lists 11 positions per film, including the drill and adjacent ticks. `seek_s` is the page target, 0.04 frame inside the selected frame. `video_pts_s` is that frame's leading timestamp. Multiple ticks can share one frame.
- [clock.csv](clock.csv) contains small grayscale digit templates from the source footage. The release check used FFmpeg to decode each frame and compare independently sought clock crops with sequential decoding. It also checked the game's replay data and compared the AAC audio with the original WAV at 10%, 50% and 90% of each film. Browser rendering and speaker playback were outside this test.

在本目录运行以下任一命令。将 `PATH_TO_PAGE` 替换为包含 `assets`、`frames` 和 `video` 的解压目录。第一条使用 Python 3 核对文件摘要、输入表、定位规则和抽样数据。第二条额外使用 FFmpeg 和 NumPy 解码并复查主计时和寻址。音源对照和游戏回放核验已在发布前完成。

Run either command here, replacing `PATH_TO_PAGE` with the extracted folder containing `assets`, `frames` and `video`. Python 3 checks hashes, inputs, frame mapping and samples. The second command also decodes and checks the clock and seeks with FFmpeg and NumPy. Source WAV and game replay comparisons were performed before packaging.

```text
python verify.py "PATH_TO_PAGE"
python verify.py "PATH_TO_PAGE" --decode
```

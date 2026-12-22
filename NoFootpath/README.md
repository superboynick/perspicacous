# 走不通？ / No Footpath

[![第 2,208 步，从空中可以直接瞄准后院的封印](../Gallery/courtyard.jpg)](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/No-Footpath.mp4)

[看 60 秒成片 / Watch](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/No-Footpath.mp4) · [试玩四关 / Play](../Workshop/PLAY.md) · [查看 Java 实验 / Lab](../Workshop/LAB.md)

**第七枚封印四周没有步行路线，能从空中击破吗？** 在 00:39.33 暂停。角色的脚离地约 10 米，视点到封印还有 10.69 米，已在 11 米射程内。第 2,209 个物理步开火时，距离缩短到 10.50 米。四张原图均已无伤通关。

**Can a player break a seal that a walking search cannot reach?** Pause at 00:39.33. The flight graph measures height above the ground. The range readout measures distance from the eye to the seal. At tick 2,209 the player has a clear 10.50 m shot.

| 影片时间 | 在课堂上看什么 | What to look for |
| --- | --- | --- |
| 00:00 · 00:03 | 高墙围院。Java 广度优先搜索逐层检查四邻格，只能走到 6 枚封印 | A courtyard. Four-neighbour BFS reaches six of seven seals. |
| 00:12 · 00:18 | 5-373 朝右射击。5-732 先向左移五格 | Shoot past the launch pad. On the next map, move five tiles left. |
| 00:24 | 3-992 滑铲后身高从 1.82 米降到 1.04 米，通过 1.16 米低顶 | Slide under a low ceiling. |
| 00:30 · 00:34.5 | 3-321 在第 1,988 步接手，出钩、冲刺、俯射，再冲向钟门 | Take over just before the hook. Dash over the roof, fire and dash to the gate. |
| 00:45 · 00:57 | 黄圈标出 14 种单格改法，每图实改一处。最后回到原图原速重放 | Fourteen possible erasures. Try one per maze, then replay the unedited finish. |

在 `Workshop.exe` 拖入 `3-321.mazerun`，确认槽位并按回车。按 **I → End → A → ← → ← → ] → 逗号 → B**，就能从片中同一位置接手。若当前槽位已有作品，可先按 **X** 导出。

Drop `3-321.mazerun` into Workshop, check the slot, then press Enter. Use the sequence above, with **comma** just before **B**, to practise from the same point. **X** exports an existing map.

## 重新录制 / Render

将 [Windows 游戏](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip) 和 [教学包](https://github.com/superboynick/perspicacous/archive/refs/heads/lessons.zip) 解压到同一父目录。在本说明所在目录运行命令。需要带 OpenGL 的 Windows 桌面环境、JDK 17 或 21、包含 libx264 的 FFmpeg 和 ffprobe、Python 3.10 以上及 NumPy。每次选择新的输出目录。

Extract the Windows game and lessons side by side. Run from this folder with Windows, OpenGL, JDK 17 or 21, FFmpeg with libx264, ffprobe, Python 3.10+ and NumPy. Each command creates a fresh output folder.

```powershell
$app = (Resolve-Path ..\..\perspicacous-windows\app).Path

# Simulate the full cut, save 70 stills and the audio master.
.\Capture.ps1 -App $app -Output .\Proof -Proof

# Render the MP4 and check decoded frames, chapters and audio.
.\Capture.ps1 -App $app -Output .\Render

# Recheck an existing file.
python.exe -B .\Verify.py .\Render\No-Footpath.mp4
```

可用 `-Lib` 代替 `-App`。用 `-Runs` 指定素材目录，默认先找 `../Workshop/runs`，再找同目录的 `runs`。可用 `-Jdk` 指定 JDK 根目录，`-Python` 指定 Python 可执行文件。
The script accepts `-Lib` as an alias for `-App`. Override `-Runs` to point to another copy of the ten route inputs. By default it looks in `../Workshop/runs`, then `./runs`. Use `-Jdk` for a JDK root or `-Python` for a Python executable.

[NoFootpath.java](NoFootpath.java) 在隐藏、静音的工坊里送入虚拟输入，每秒运行 120 个物理步。原速每帧前进两步，关键动作有半速、四分之一速和停格。左上保留完整 1600 × 900 游戏画幅。[Margin.java](Margin.java) 用录像位置绘制路线与高度，用搜索队列绘制地图上的逐层扩散。字体、配乐及音效取自发行包，混音使用项目的 [reel.py](sound/reel.py)。

The game draws a full 1600 × 900 frame inside the 1920 × 1080 film. The Workshop runs silently in a hidden window using virtual input and a fresh profile. The renderer reads its own framebuffer. The release JARs supply fonts and game audio. The edit includes normal speed, half speed, quarter speed and holds.

[Verify.py](Verify.py) 检查 3,600 帧时间、九章和音轨。保留 `capture` 目录时，还会比对 70 张原帧、73 个游戏声音事件及九章的双声道波形。复核操作时看 `frames.csv`、`events.csv`、`master.tsv` 和 `marks.tsv`。不同显卡或编码器可能产生不同的画面字节。

The verifier checks every frame timestamp, all nine chapters and the soundtrack. With the original `capture` directory it compares 70 reference images, 73 in-game cues and both audio channels in each chapter. For reproducibility compare the CSV and TSV logs. Encoded bytes can vary by GPU or encoder.

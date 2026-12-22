# Keys Only · 用 Java 重新录制

这条 100 秒的影片用真实关卡重放四份模拟键盘录像。主画面为 1536 × 864，教学栏位于右侧及底部，合成画面 1920 × 1080。角色视角、游戏声音事件和右侧路线来自同一局。开头和结算会短暂停住，关键动作放慢到半速，最后一段为原速。

| 影片起点 | 选关 | 输入录像 | 物理步数 | 游戏内时间 |
| --- | --- | --- | ---: | ---: |
| 0:00 | 2 → 1 | [五投五接](../Keys/2-1-easy.ctape) | 1,988 | 16.567 秒 |
| 0:29 | 3 → 1 | [三键完赛](../Keys/3-1-easy.ctape) | 1,995 | 16.625 秒 |
| 0:51 | 1 → 1 | [化魔越墙](../Keys/1-1-easy.ctape) | 3,271 | 27.258 秒 |
| 1:28 | 2 → 1 | [冲刺 S 级](../Keys/2-1-s.ctape) | 1,057 | 8.808 秒 |

[下载教学包](https://github.com/superboynick/perspicacous/archive/refs/heads/lessons.zip)和 [Windows 游戏](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip)，把它们解压到同一父目录。进入 `perspicacous-lessons`。需要 JDK 17 或 21，按需选择以下命令。每次都会创建独立的临时档案。

```powershell
$app = (Resolve-Path ..\perspicacous-windows\app).Path

# Check all four routes with no window or GPU.
.\Make\Capture.ps1 -App $app -Simulate

# Run the real renderer in a hidden window, save the timeline and 33 stills.
.\Make\Capture.ps1 -App $app

# Add FFmpeg, ffprobe, Python 3.12, NumPy and the extracted game source.
.\Make\Capture.ps1 -App $app -Movie -Game ..\perspicacous-main
```

第三条命令使用[游戏源码](https://github.com/superboynick/perspicacous/archive/refs/heads/main.zip)中的 `tools/sound/reel.py` 混入原声和音效。输出在新目录的 `edit` 子目录。`Audit.py` 验证四个章节、6,000 帧显示时间、296 条音效与物理步的对应关系，也会把解码后的画面和音频与合成前素材比较。不同版本的编码器可能压出不同的 MP4 文件。用于核对操作的是 `frames.csv`、`events.csv` 和 `audio.tsv`。

## 读一次投掷

[KeyRun.java](KeyRun.java) 从 [inputs/2-1-s.csv](inputs/2-1-s.csv) 读取原始模拟键盘的闭区间。物理每秒走 120 步。从第 909 步开始投出武器，第 945 步按 Q，转身早于击落 16 步。第 1,018 步接回新枪，第 1,057 步到终点。按住状态在键帽里填色，短按后边框短暂发亮。方向键输入按每秒 60 次读取，记录中的转向在各帧第一步生效。断层用 E 自动复位时，下一段的朝向由游戏给出。

[LiveMap.java](LiveMap.java) 调用与游戏相同的路线绘制代码。[KeyPanel.java](KeyPanel.java) 在保留完整游戏画面的前提下绘制键帽和路线表。[ClearCards.java](ClearCards.java) 的提示按原速帧编号。[KeysOnly.java](KeysOnly.java) 每帧推进零、一或两个固定物理步，直接把游戏帧缓冲送给编码器。只读游戏录制数据，全程不采集桌面或用户输入。`letters/fonts` 的 Noto Sans SC 子集为教学提示补了 36 个字形，附带 [OFL](letters/fonts/notosanssc-OFL.txt)。

## Render the film

Extract the game and the lessons archives side by side. From the lessons folder run the PowerShell commands above with JDK 17 or 21. **-Simulate** checks all four tapes against the held key intervals. The default mode draws the entire film silently in a hidden OpenGL window. **-Movie** also needs FFmpeg, ffprobe, Python 3.12 with NumPy, and the main source tree for the original soundtrack. The output directory includes input timing, event timing and chapter-aligned frame captures.

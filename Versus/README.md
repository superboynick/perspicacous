# CUTLINE VERSUS  ·  一块键盘，两条路线

[![同屏竞速，终钟、雪盲和断层三位跑者](../Gallery/versus.jpg)](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/Versus.mp4)

[看 60 秒实机 / Watch in 1080p60](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/Versus.mp4)　·　[Windows x64](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip)　·　[双人按键表](https://github.com/superboynick/perspicacous/tree/main/versus)

**两个人一起玩**　解压游戏，打开 `Versus.exe`，按 **3** 和回车。倒计时出现，P1 按住 **W + 空格**，P2 按住 **I + 逗号**。每过一道门，P1 点 **E**，P2 点 **O**。按 **F1** 可以测试多人按键，按 **F4** 切换分屏方向。

**一个人研究路线**　按 **2 → F6** 看雪盲的两种投枪顺序。按空格半速循环，按住 Tab 对照路线。**B / N** 让两个人从所选录像的同一个计时点出发。按退格返回原来的回放位置。

[18 个动作练习](Practice.zh-CN.md)　·　[18 practice cards](Practice.en.md)　·　[帧号、坐标和命中顺序](Highlights.tsv)　·　[下载练习单及 Java 复验程序](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/CUTLINE-Splits.zip)

| 片中位置 | 可以试的动作 | Scene |
| --- | --- | --- |
| 0:00 | 终钟 06，化魔后钩住日蚀下的圆环 | Hook across Black Sun |
| 0:04 | 断层 01，F1 同时试两套开局键 | Check both key banks |
| 0:07.33 | 同时起跑。过门后点 E 或 O 回正 | Simultaneous starts |
| 0:16 | 从第二道门后剪到最后一段。两人最终用时 16.183 和 17.017 秒 | Last gate and score |
| 0:21 | 雪盲 01，按 F6，再按空格看半速循环 | Half-speed lesson |
| 0:30 | 观察 3 → 5 → 4 与 3 → 4 → 5 | Last two drones |
| 0:36 | 终钟 01，打碎两枚封印后点 Q + E 掉头化魔 | Turn and transform |
| 0:40 | 断层 03，沿黄色墙面跨过缺口 | Wall run in stacked view |
| 0:44 | 回到本场录像，按 B 比第一段。P1 慢了 29 个模拟步 | Race the replay segment |
| 0:51 | R 重练，同时起跑，双方都是 1.950 秒 | Retry and tie |

**差距怎么算？** 从第 3 次命中算起，左路用 590 步打掉最后两架，右路用了 886 步。相差 296 步，按每秒 120 步是 2.467 秒。这一段包含不同的移动和瞄准动作。片中的整局计分则按两块秒表显示的毫秒数相减。[Java 课堂包](https://github.com/superboynick/perspicacous/archive/refs/heads/classroom.zip) 中的 `Lab.cmd split` 可以重算两段，再改下标测别处。

The game simulates each lane independently. Practice starts both players from the checkpoint of a single recording. Open **Versus.exe**, press **3**, then **Enter**. Hold **W + Space** and **I + comma**. Tap **E / O** at each of the first five gates. For a lesson, press **F6** in the lobby, **Space** to loop and **B / N** to race a segment together. Use **Backspace** to resume watching.

## 录制方法 / Capture

[Duet.java](Duet.java) runs the published game in a hidden OpenGL window, feeds it simulated keys, and reads its own framebuffer. It never sends keys to the desktop. The full harbor race continues through 456 omitted video frames. Other shots use the included Push and Rookie recordings and the completed harbor round. [DuetBoard.java](DuetBoard.java) adds captions, labels, key highlights and the end slate. A brief glow keeps one-frame key taps legible. The two views come from the game throughout the races.

[DuetClips.java](DuetClips.java) records actual sound commands. [mix.py](mix.py) uses the game samples, their gain, pitch, stereo pan and stop times, with one continuous 180 BPM music track. [check.py](check.py) checks PCM and encoded loudness, duration and peaks. The film contains simulated input and an offline sound mix. Hardware input latency and speaker output are outside this test.

[Picture timing](play.csv) · [Audio commands](duet.tsv) · [Source for the Windows game](https://github.com/superboynick/perspicacous/tree/c0c37be256ddc74f8c1eb0cef8bb9a09f3b02683) · [English captions](../Versus.en.srt) · [中文字幕](../Versus.zh.srt)

## 重拍 / Render

Use the [lesson archive](https://github.com/superboynick/perspicacous/archive/refs/heads/lessons.zip) and [Windows game](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip). From this `Versus` folder, point `-App` at the extracted game or its `app` folder and choose a new output directory. The first command needs JDK 17 or 21 and a working OpenGL desktop. The second also needs FFmpeg with libx264, ffprobe, Python 3.12 and NumPy. Use `-Jdk` for a full JDK path or `-Python` for a Python executable. If a 1920×1080 window cannot be allocated, append `-Preview` for 960×540.

```powershell
.\Render.ps1 -App ..\..\perspicacous-windows -Output .\Test -Proof
.\Render.ps1 -App ..\..\perspicacous-windows -Output .\Film
```

仅验收可用 `-Proof`，核对 3,600 帧的脚本、87 张抽帧和音效指令。脚本会逐行检查两份时间表。完整成片在 `Film\capture\Versus.mp4`。不同 GPU、字体栅格和编码器可能让像素或压缩后的文件字节不同。

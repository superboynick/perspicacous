# VERSUS · 89 条路线的完整复验

[看 18 关的 Rookie 和 Push 差距](Expected/Relay.csv) · [核验结果与范围 / Findings](RESULTS.md) · [不同录像的所有有序组合与同轨对照](Expected/CheckAllPairs.csv)

从 [Windows 版](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip) 解压出带 `Versus.exe` 的游戏目录。安装 JDK 17 或 21，在这份说明所在目录打开 PowerShell。把 `-App` 改成游戏目录或其 `app` 子目录的路径。每次运行选择一个新的输出目录。

Extract the Windows game with VERSUS. Run from this folder with a JDK 17 or 21 installation. Use the game folder or its `app` subdirectory for `-App`. Each test creates a fresh output folder. The Java checks work offline, without a window, audio output or saved profile.

```powershell
.\Verify.ps1 -App ..\..\..\CUTLINE\app -Output .\Results
```

- 如果要指定 JDK，附加 `-Jdk "C:\path\to\jdk"`。To select a JDK, supply its installation folder.
- 要改动 Java 后再测，附加 `-Game "C:\path\to\source"`。它重新编译分屏模式的五个类，关卡物理与依赖仍取自游戏包。Use `-Game` with the source root to compile the five VERSUS classes against the packaged game.
- 若要测量真实音频素材的双声道混音，另需 Python 3.10 以上、NumPy 和命令行 FFmpeg。使用下面的命令。For optional stereo analysis install Python 3.10+, NumPy and FFmpeg on the command path. Use `-Python` for an explicit interpreter path.

```powershell
.\Verify.ps1 -App ..\..\..\CUTLINE\app -Output .\WithAudio -Waveforms
```

## 看哪些结果

**CheckAllPairs.csv** 一行代表同一关的一个有序组合。376 种不同录像的配对都会在实际选择器上双向遍历、左右互换。另有 89 个同轨对照从测试程序直接启动。每组按 30、60、120、144、165、240 和 360 Hz 模拟显示调度。程序插入发令等待与卡顿，用原始输入表二分查找此时应该执行的物理步，再检查回放、回退和胜负。

列 `left_ms`、`right_ms` 是两份录像各自的毫秒成绩。`gap_ms` 取左减右。负数表示左边更快。`draws` 是七轮中显示成绩相同的次数。调度帧数只描述自动化输入，不衡量电脑的渲染帧率或真人反应。

Each row covers one ordered pair. The selector can display 376 different-recording pairings. Another 89 trials pair a recording with itself as a control in the simulation. For each pair the checker verifies seven frame schedules, playhead placement, artificial stalls, replay starts and the rounded winner. Negative `gap_ms` means the left recording is faster. The row's two base times exclude the simulated reaction delays. These frame counts measure simulated scheduling only.

**GhostLab.csv** 逐步比较实际渲染器在两种轨迹上算出的步态。第一种保留完整路线，第二种只保留短轨和最后落脚点。两路额外等待分别为 8 和 412 毫秒。每个组合再做 10 次逆向定位。`max_phase` 用完整步态周期表示差值，`max_speed` 的单位是米每秒。瞬移恢复与站立状态分开计数。代码通过 Java 反射只读检查本工程 `GhostRunner.Track` 的字段，若重命名这些字段，需同步修改测试。

The animation check compares the actual renderer's gait computation at each physics step with a full route versus the short live trajectory. The two start offsets are 8 and 412 milliseconds. There are ten backward seeks per pair. Phase is measured in stride cycles, speed in metres per second. Stationary poses and teleports have separate checks. Reflection accesses the project's own private gait index in `GhostRunner.Track`.

**capture/mix.tsv** 记录真实的游戏播放调用。每行包括场景、配乐、60 Hz 帧号、声道来源、音效、增益、音高和声像。来源 −1 表示公共提示，0 是左侧，1 是右侧。每次都从重新开始的同看界面进入。测试把同一游戏包中的 72 个 WAV 音效和 7 首场地音乐复制到 `capture/audio`。

**capture/Stereo.csv** 只在 `-Waveforms` 时生成。正常速度覆盖 465 种组合，18 关的 Rookie / Push 正反序再测两倍速度、每秒四次更新及整段卡顿后一次追帧。混音按游戏给出的增益和音高重采样，使用等功率声像。配乐按稳定播放时的增益加入。FFmpeg 测量默认与满音量两档的综合响度和真峰值。`p1_db` 与 `p2_db` 分别表示本方音效在本方声道相对另一声道的能量差，计算时排除公共提示与配乐。播放设备、耳机、室内反射和操作系统的空间化处理都会影响实际听感。

The optional reference mix uses the actual WAV and Ogg resources, in-game gain, pitch and pan calls, equal-power stereo and steady-state music gain. Two effects stems are measured separately from UI and music. FFmpeg measures loudness in LUFS and peak in dBTP. This model reports channel separation and headroom. It cannot predict a particular audio device, headphone or spatial processing mode.

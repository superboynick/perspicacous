# CUTLINE 实机教学录制

- **[迷宫工坊，40 秒](WorkshopTour.md)**　改一块墙、跑钥匙孔，再在天际线的第四钩前接手。含双语提示、按键和实时高度曲线。
- **双键开局，35 秒**　下文讲解三种开局的测量与录制。

[图文上手指南](../../docs/START.md) · [35 秒短片](https://github.com/superboynick/perspicacous/raw/refs/heads/media/First-Moves.mp4) · [离线放映室](https://github.com/superboynick/perspicacous/archive/refs/heads/media.zip)

三个演示直接运行游戏的 `Controls`、`DashBuffer` 和 `Session`。它们使用进程内的模拟键盘，保持开局朝向，不移动电脑上的鼠标。录制工具通过游戏的帧缓冲读回图像，不会抓取桌面或麦克风。编译和运行游戏本身不需要这个目录。

## 复查按键时机

用 JDK 17 或 21 在源码根目录打开 PowerShell。先运行 `.\gradlew.bat installDist`，或把第一行的目录换成[免安装版](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip)解压后的 `app` 目录。以下检查不需要 OpenGL。

```powershell
$lib = (Resolve-Path build\install\cutline\lib).Path
javac --release 17 -encoding UTF-8 -cp "$lib/*" -d build\openings tools\demos\OpeningInput.java tools\demos\OpeningTimings.java
java "-Djava.awt.headless=true" -Xmx150m -cp "build\openings;$lib/*" bell.OpeningTimings
```

输出的七行数据应与 [samples.csv](samples.csv) 一致。第一列为毫秒，后面各列是达成动作的物理步数。把步数除以 120 可得秒数。例如 `23 / 120` 约等于 0.192 秒。模拟以 60 Hz 读取按键，逐列改变终钟 `F` 相对 `G`、雪盲 `G` 相对 `W`、断层 `D` 相对第二门出现的时机。

[OpeningTimings](OpeningTimings.java) 另外重跑断层第三门。调整空格相对 W 的时机、D 相对第二门提示的时机和第三门后的松手时机。每次按 D 都同时松开空格。30、40、60、120 Hz 分别运行 1,530、2,093、4,522、588 次，共 8,733 次。每次检查过门数、落水、复位、突进、落地状态和停稳时的速度。表中的时机模拟不包含操作系统、实体按键或显示器的延迟。

## 重建影片

录制还需要支持游戏的图形驱动、FFmpeg（含 libx264）、ffprobe、Python 3.12 和 NumPy。输出路径请选一个新目录。录制时使用隐藏静音窗口。输出有一份 MP4 和一个 `capture` 文件夹，里面保留无声母片、逐帧输入、逐事件音效表和混音 WAV。

```powershell
.\tools\demos\Capture.ps1 -Lib $lib -Output build\first-moves
```

[FirstMoves](FirstMoves.java) 从第 0 帧开始计数，章首保留两秒准备时间。[OpeningInput](OpeningInput.java) 每两步读一次键盘。定格时重用上一帧游戏图像，游戏时钟停止。慢放时按原顺序显示每个物理步。[MovesLayout](MovesLayout.java) 把键帽、字幕和标记放在原生 1280 × 720 游戏画面的外面，总画面为 1600 × 900。短片使用 [reel.py](../sound/reel.py) 混入配乐和真实事件音效。

| 章首帧 | 内容 | 动作对应的物理步 |
| ---: | --- | --- |
| 0 | 终钟，先 1/8 速再半速 | 第 1 步开火和钩索，第 23 步破印，第 25 步双键都已松开 |
| 480 | 雪盲，1/4 速 | 第 41 步击落，第 66 步接枪，第 108 步翻越，第 147 步落地 |
| 1080 | 断层，原速 | 三门依次在第 234、549、913 步通过。显示第 550 步后再跑 18 步，下一次读键换成 D。第 933 步只剩 W，第 945 步两键都已松开 |

`frames.csv` 每行记录从 0 编号的输出帧、世界编号、已走的物理步数、按键掩码、本帧新走的步数和目标数。`W=1`、`G=2`、`F=4`、`空格=8`、`D=16`。比如 `17` 表示 W 和 D 一起按住。终钟的第 23 步会在第 208 帧定格。断层原速时一帧走两步，第 549 步的提示出现在第 1474 帧，此时画面已走到第 550 步。

发布版共 2,100 帧。35 秒的立体声 WAV 每个声道有 1,543,500 个采样。检查复现结果时，以步骤、画面计时和音轨为准。图形驱动、压缩器版本和编码线程调度都会影响成片的文件摘要。

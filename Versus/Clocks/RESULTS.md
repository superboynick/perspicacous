# VERSUS · 实测结果 / Findings

**雪盲第六关的两条新路线相差 16.566 秒。** Rookie 50.183 秒，Push 33.617 秒。断层第一关的差距最小，18.183 秒对 14.358 秒。调换左右视角仍由 Push 先到。[Relay.csv](Expected/Relay.csv) 列出每关的成绩和正反序检验。毫秒差直接用画面上两项成绩相减。

**Push finished first on all 18 courses in either lane.** The largest gap was 16.566 s on Whiteout 06, and the smallest was 3.825 s on Breakline 01. The gap subtracts the two displayed times in milliseconds.

| 项目 / Check | 全部 / All | 其中 Rookie 与 Push 互换 / Relay subset |
| --- | ---: | ---: |
| 同关有序组合 / Ordered pairs | 465 | 36 |
| 七种调度下的比赛 / Trials | 3,255 | 252 |
| 模拟显示帧 / Scheduled display frames | 13,335,460 | 1,345,730 |
| 插入卡顿 / Stalls | 16,404 | 1,586 |
| 指定定位时刻 / Seek targets | 26,040 | 2,016 |
| 计时核对 / Clock checks | 1,676,082 | 166,632 |
| 完整步态比较 / Moving poses | 2,672,439 | 268,090 |
| 复位检查 / Teleport checks | 7,084 | 727 |
| 静止姿态 / Stationary poses | 381,419 | 38,423 |
| 离线混音 / Stereo mixes | 573 | 144 |
| 音效播放调用 / Effect calls | 121,127 | 27,234 |

## 计时与输入

每轮完整复验含 376 个可实际选择的配对与 89 个相同录像的对照。内置路线按关卡排列。七种显示调度加上受控卡顿，共推进 10,179,632 个双人共用时钟步。每次到达指定时刻后再前进一步，检查回退、恢复和胜负。用原始按键索引二分查找应完成的步数。JDK 17、21 均以源码及独立 JAR 分别运行，三个 Java 输出逐字节一致。表内是每次复验的数量。

The test uses the real recording selectors for 376 different-recording pairs plus 89 same-recording controls. The shared clock advanced through 10,179,632 steps. Each trial uses two independent simulations. The table reports one full pass. The figures describe virtual scheduling, independent of display hardware, rendering speed or human reaction.

## 步态

[GhostLab.csv](Expected/GhostLab.csv) 比较实际渲染器的短轨与完整轨迹。按 120 Hz 检查两侧，另为每对录像做 10 次反向定位。短轨最多 11 点。步态相位最大偏差为 0.000022888 圈，腾空与蹲伏权重最大偏差分别为 0.000009537、0.000005722。速度最大偏差为 0.005952835 m/s。左右两侧的本地浮点时钟不同，相邻两步的时间间隔会略有舍入。

The display window held at most 11 samples. The largest phase difference was 0.000022888 of a stride cycle. The largest difference in the derived speed was 0.005952835 m/s. The pose checks exercise the actual gait calculation in Java, without opening an OpenGL window.

## 声音

[Stereo.csv](Expected/Stereo.csv) 记录实际素材和播放调用的离线模拟。每位玩家的音效在自己声道上更强，能量差最小为 7.10881 dB。以下值均取该组的最高真峰值。

| 调度 / Mix | 数量 | 满音量 dBTP | 默认音量 dBTP |
| --- | ---: | ---: | ---: |
| 60 Hz 原速 / Normal | 465 | −4.3 | −6.0 |
| 60 Hz 两倍速 / Double | 36 | −5.2 | −7.3 |
| 4 Hz 原速 / Burst | 36 | −5.2 | −7.6 |
| 一次追帧 / Single update | 36 | −4.1 | −5.9 |

These are equal-power stereo estimates using the actual game assets and paired playback commands. The smallest channel advantage was 7.10881 dB in the individual effects stems. The model excludes device-specific output processing. Different FFmpeg or NumPy versions can give slightly different numerical results.

## 复现范围

[核验方法](README.md) · [89 个 classpath 录像](Expected/inputs.sha256) · [五个受测 Java 源文件](Expected/production.sha256) · [受测 JAR 快照](Expected/libraries.sha256) · [结果文件](Expected/results.sha256)

Windows x64 上分别使用 Temurin JDK 17.0.21.1 与 21.0.12.1、Windows PowerShell 5.1 与 PowerShell 7。JAR 快照用于记录检验时的版本。后续若只修改菜单，文件指纹也可能变化。`results.sha256` 使用生成目录下的相对路径。外部资源清单 `inputs.sha256` 的路径相对各自 JAR 根目录。音频测试无需播放设备。

Source and JAR tests ran on Windows x64. The JAR fingerprints describe the particular snapshots tested. Later changes to the menu can alter them independently of the replay engine. Result paths are relative to the generated folder. Tape paths are relative to the root of their respective classpath resources.

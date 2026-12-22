# CUTLINE VERSUS · RelayPlay

[中文练习单](Practice.zh-CN.md) · [English practice card](Practice.en.md) · [18 处关键帧 / 18 cues](Reference/Highlights.tsv)

在选关页按 **F6**，空格半速循环。按 **B** 让两人一起练左侧分段，**N** 练右侧。先试终钟 06 的化魔出钩、雪盲 01 的 5→4 连投，或断层 03 的贴墙跑。

Press **F6** in the lobby, then Space for a half-speed loop. **B** starts both players on the left segment and **N** on the right. Try Black Sun's demon grapple, Lift Pass's 5→4 throw sequence or Sea Wall's wall run.

## 重跑验证 / Reproduce the checks

在本目录打开 PowerShell。需要完整的 VERSUS 游戏 `app` 目录和 JDK 17 或 21。下列路径可替换。第一条运行全部无窗口测试，后两条演示不同参数。

Open PowerShell here with a matching VERSUS `app` directory and JDK 17 or 21. Adjust paths as needed. The first command runs the entire windowless suite. The others show optional settings.

```powershell
.\Verify.ps1 -App '..\..\..\CUTLINE\app'
.\Verify.ps1 -App '..\..\..\CUTLINE\app' -Jdk 'C:\jdk-17' -Capture -Output '.\run-01'
.\Verify.ps1 -Classpath '..\..\..\CUTLINE\app\versus-1.0.0.jar;..\..\..\CUTLINE\app\*' -CleanShots -Language en
```

- `-App` 指向游戏 JAR 目录，自动优先加载 VERSUS 的中文字体和资源。也可用 `-Classpath` 指定完整 Java 类路径。脚本只编译测试代码，无需联网。
- `-App` points at the game JAR folder and loads VERSUS fonts and resources first. Alternatively, pass a complete Java classpath with `-Classpath`. Only the tests are compiled. Everything runs offline.
- `-Output` 应为新目录，默认放在系统临时目录。脚本把临时资料、从游戏解出的 36 条原始录像及键谱、八张报告和摘要都放在这次输出内。测试用虚拟键鼠。
- `-Output` must be a new folder and defaults to a unique temporary one. It holds a test profile, 36 extracted tapes with key schedules, eight reports in `Results` and a summary. The controls are virtual.
- `-Capture` 需要桌面 OpenGL。隐藏窗口逐关验证回放定位、F6 循环和 B/N 接管，输出 54 张 1600×900 PNG。`-CleanShots` 另存 18 张关闭回放栏的画面。`-Language` 可设 `zh` 或 `en`。
- `-Capture` needs desktop OpenGL. A hidden window checks keyboard navigation, F6 loops and B/N handoffs, then saves 54 PNGs at 1600×900. `-CleanShots` adds 18 views with replay controls hidden. `-Language` accepts `zh` and `en`.

## 证据 / Evidence

| 文件 / File | 说明 / What it checks |
| --- | --- |
| [Bell.csv](Reference/Bell.csv) | 终钟六关 882 组开局均在首秒内无伤取一枚封印。714 组在 #23 命中，其余在 #51 拾取。<br>All 882 paired starts took a seal within one second without damage. 714 hit at #23 and 168 picked it up at #51. |
| [Snow.csv](Reference/Snow.csv) | 雪盲 01 左转 260、280、300、320、340 毫秒的 2,835 组均两投两接、无伤取前两架。放宽至 220–380 毫秒，5,103 组中有 4,405 组成功。<br>All 2,835 pairs across five sampled turns from 260 to 340 ms got two hits and catches without damage. The full 220–380 ms sweep passed 4,405 of 5,103. |
| [Port.csv](Reference/Port.csv) | 断层六关 1,344 场双人跑，2,688 侧全部完赛且无坠落。每过一道非终点门复位一次。<br>All 2,688 lanes in 1,344 races across six Breakline courses finished with zero falls. Each used one reset per nonfinal gate. |
| [Times.tsv](Reference/Times.tsv) · [Splits.tsv](Reference/Splits.tsv) | 90 场双人复录，180 侧与对应原录像逐字节一致。36 条独立路线共 134,134 步，2,723 段按键，314 个目标，雪盲 122 投 122 接。<br>90 paired races reproduced all 180 lanes byte for byte. The 36 unique runs include 134,134 ticks, 2,723 key intervals, 314 objectives and 122 throws with 122 catches. |
| [Drills.tsv](Reference/Drills.tsv) | 338 个可接管分段在 120、165、360 Hz 共实跑 1,014 场双人赛，双方均在原步数完成。114 段继承上一道门的持续跳跃。<br>Both players finished every segment on the original tick in 1,014 paired races covering 338 legs at 120, 165 and 360 Hz. 114 segments continued a held jump. |
| [Highlights.tsv](Reference/Highlights.tsv) · [Actions.tsv](Reference/Actions.tsv) | 左侧 Push、右侧 Rookie 的 18 个同帧对照及 3,645 行动作、事件和定位记录。<br>18 matched frames with Push left and Rookie right, backed by 3,645 rows of inputs, events and cue points. |

[Scenes.tsv](Scenes.tsv) 的 `in_tick`、`tick`、`out_tick` 分别是循环起点、定格时刻和回跳点。若用普通 `V` 回放，按 `Home` 后可照 `jog` 列定位。`R/L` 指方向键右/左，数字是按键次数。例如 `D2 ]5` 是两次 D、五次右方括号。

In [Scenes.tsv](Scenes.tsv), `in_tick`, `tick` and `out_tick` mark loop start, cue and rewind. In ordinary `V` playback press Home, then follow `jog` to reach the same tick. `R/L` denote right/left arrows. A suffix counts presses, so `D2 ]5` means D twice and right bracket five times.

[测试方法与边界 / Sampling and limits](Method.md)

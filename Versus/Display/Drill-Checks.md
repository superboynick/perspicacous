# CUTLINE VERSUS 分段练习与课程复验

2026 年 12 月 22 日，从公开 Windows 游戏包直接读取 `CUTLINE/app`，在 Temurin 17 和 21 上分别运行七种画幅。每轮 23,576 帧，每帧检查 OpenGL 状态。两轮各保存 307 张 PNG，逐一核实尺寸后，同一台机器上对应文件的 SHA-256 全部相同。[逐档对照表](Drill-Comparison.csv) 列出两次运行的 JDK 版本、帧数、截图数和差异数。

| 画幅 | 每档截图 | 观察重点 |
| --- | ---: | --- |
| 800×1080、1280×720、1920×800 | 85 | 窄屏计时、暂停、上下分屏课程提示、分段结算 |
| 800×450、1024×768、1680×720、1920×1080 | 13 | 最小窗口、4∶3、宽屏、桌面原生尺寸 |

测试逐关打开 18 个 F6 课程，分别按 B 和 N 从同一录像起点练习，检查双方起始时间、回看位置、循环边界和手动单步。另用模拟指针分别点按时间轴、两路练习按钮、暂停菜单、重新练习和返回录像。断层第一关覆盖同分、错峰到达、提前结算和练习不计胜场。完整比赛还检查录像导入导出、失焦暂停和双人操作。

## 在 Windows 离线复验

将两个 PowerShell 脚本与 `TwinDrillJourney.java` 放在同一目录。在该目录打开 PowerShell，指定解压后的游戏 `app` 文件夹。脚本直接加载包内的 `versus-1.0.0.jar`。若 `javac.exe` 已在 PATH 中，可省略 `-Jdk`。可用 JDK 17 或 21。

```powershell
$app = '..\..\..\CUTLINE\app'
.\Verify-Drills.ps1 -App $app -Full
```

省略 `-Full` 会运行前三档。也可用 `-Sizes '1280x720'` 仅测一档。每轮输出保存在独立的 `drills-*` 目录中，首行打印目录位置，完成后写入 `Summary.csv`。用 `-Output` 指定输出父目录，默认使用系统临时目录。七档 PNG 每轮约 477 MiB。

如需对照两套 JDK，可将下例的相对路径替换为实际位置。对照脚本读取两次的摘要和 PNG，按画幅及场景名比较尺寸和文件哈希。不同显卡或驱动可能改变渲染像素，`REVIEW` 提醒复查对应画面。

```powershell
.\Verify-Drills.ps1 -App $app -Full -Jdk '.\jdk17' -Output '.\run17'
.\Verify-Drills.ps1 -App $app -Full -Jdk '.\jdk21' -Output '.\run21'
$a = (Get-ChildItem '.\run17' -Directory -Filter 'drills-*' | Sort-Object LastWriteTime -Descending | Select-Object -First 1).FullName
$b = (Get-ChildItem '.\run21' -Directory -Filter 'drills-*' | Sort-Object LastWriteTime -Descending | Select-Object -First 1).FullName
.\Compare-Drills.ps1 -First $a -Second $b -Output '.\My-Comparison.csv'
```

测试需要可用的图形环境。脚本用隐藏、静音、无边框 OpenGL 窗口渲染，输入由测试提供，不接管系统指针，不读取玩家存档。硬件键盘多键冲突、独占全屏切换和声音需单独检查。

## 对照截图

在输出目录进入对应分辨率下的 `view-*` 文件夹。颜色和可读性请看实图，自动断言覆盖操作、计时和比赛状态。

- 800×1080 的 `concede.png`、`full-concede.png` 和 `p2-end.png` 分别显示练习提前结算、整局提前结算和第二人获胜。提前结算提示在秒表下方，练习按钮独占中间一行。
- 1280×720 的 `early-pause.png`、`early-end.png` 和 `tie-end.png` 可检查提前结束说明、未完赛和同分。练习成绩下方的数字是相对原录像的用时差。
- 1920×800 的 `cue-alt-0-0.png` 展示上下分屏课程。提示与下路按键栏分开，底部 B 和 N 文字随方向切换。用 `loop-2-2.png` 和 `free-2-2.png` 对照循环与单步。

公开 Windows 包的 `versus-1.0.0.jar` SHA-256 为 `accfb2e8f463e8b829914f763fc8a0f4678b588aecad020083bfa8fedb6c4b3c`，主游戏 `cutline-1.0.0.jar` 为 `7ba22864b66a43b4245e3a9392d2cb5fce89cd4c14436e4379a0b2e5dfdea6be`。

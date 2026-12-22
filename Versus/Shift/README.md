# VERSUS 晚间复验

适用于含 TwinDrill 的 Windows 版游戏。Windows PowerShell 5.1 或 PowerShell 7 均可，需 JDK 17 或更新版本。在本说明所在目录打开 PowerShell。把 `-App` 指向解压后的游戏目录或其中的 app 文件夹。每次使用全新的输出目录。

```powershell
& .\Shift.ps1 -App ..\..\..\CUTLINE\app -Output .\Overnight -Minutes 780 -Fps 5
```

如果 app 中尚无双人模式，附加 `-VersusJar .\build\libs\versus-1.0.0.jar` 指定对应版本。脚本只把这一个双人 JAR 和 app 中其余 JAR 复制进输出目录，避免长测锁住发行文件。用 `-Jdk` 可指定含 bin 的 JDK 安装目录。短测改为 `-Seconds 114`，省略时长则默认 90 秒。帧率可选 4 或 5。

测试直接在当前 PowerShell 中运行，游戏窗口隐藏、静音，无系统输入和鼠标捕获。启动时检查窗口尺寸和焦点。输入只来自进程内按键表。程序把 JVM 的主目录、临时文件、原生库、配置和日志放到输出目录。无需真正的玩家存档。保留连接到可用 OpenGL 驱动的桌面会话，防止电脑休眠打断实际采样。

在同一目录打开另一个 PowerShell 查看状态。需要提前结束时才去掉最后一行的注释。

```powershell
$run = '.\Overnight'
Get-Content -LiteralPath "$run/events.csv" -Tail 4
# New-Item -Path "$run/STOP" -ItemType File
```

## 测什么

- 以 3-1、2-1、1-1、3-2、2-2、1-2 的顺序交替切换世界，直到 1-6。每圈覆盖 18 关。下一圈切换语言和对战录像。
- F6 找到同一教学帧，F4 切换画面，半速看完一个完整循环。B 和 N 分别从该地点取回两个分段。每次都检查两名玩家的起始状态，倒计时结束后以各自的按键执行相同动作，重试并返回原始教学点。
- V 按正常速度播放所选录像，切回另一种布局，打开小地图，跑到结算，核对两边成绩和胜负。再次回看分段，返回结算后检查成绩未被改写。
- 每次调用真实的 TwinDesk.frame，参数为上次显示采样到这次的实际间隔。每帧等 glFinish 返回，再检查 glGetError。每次同关回到选关页时比较 libGDX 管理的资源数，程序退出后与初始值对照。
- 时限按实际运行时间计算，可在任何阶段结束。提前停止时最后一关可能未完成。取整的完成圈数不包括这一部分。

## 看哪些文件

- `events.csv` 包含事件节点、约 10 秒一次心跳和结束记录。wall_s 从渲染初始化完成后开始，utc_ms 为系统时间。hand 为 0、1 或 −1，分别表示 B、N 或未接管。
- `batch` 表示本行统计的帧数。avg_frame_ms 与 max_frame_ms 包含画面提交、逻辑和显卡同步。max_gap_ms 包括帧率限制的等待。slow_frames 累计超过一帧预算的绘制次数。绘制耗时只代表此测试条件。
- 内存、直接缓冲区和 libGDX 原生分配以字节计，gc_count 与 gc_ms 是累计值。各项采样峰值只覆盖记录时刻，显存没有纳入。
- 正常退出时才有 `summary.txt`，完整运行应见 `reason=duration` 和 `disposal=ok`。如出现 `reason=stop_file` 则为主动提前结束。运行错误查看 `run.err` 和最后几行 CSV。编译错误查看 `compile.err`。当次的 JAR 指纹在 `jars.sha256`，源码快照在 `Shift.java`。

## 可选的全关分段检查

`HandoffCheck.java` 可直接读取上述运行保留的 app 快照。它覆盖全部 18 关、两个接管键、两档帧率和三种定时偏移，各模拟倒计时和起跑后约一秒，共 216 次。它检查同一关的两套输入映射对称性。这里没有加载图形设备，也不判断这一秒内能否完成分段。下例从工具目录运行。

```powershell
$test = New-Item -ItemType Directory -Path .\Handoff
javac --release 17 -encoding UTF-8 -cp '.\Overnight\app\*' -d $test.FullName .\HandoffCheck.java
java "-Duser.home=$($test.FullName)" "-Djava.io.tmpdir=$($test.FullName)" -cp '.\Handoff;.\Overnight\app\*' bell.HandoffCheck
```

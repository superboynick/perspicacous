# CUTLINE · 发行版复验 / Release checks

[Windows 游戏](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip) · [完整源码](https://github.com/superboynick/perspicacous/archive/refs/heads/main.zip) · [先看实测范围](https://github.com/superboynick/perspicacous/blob/main/docs/VERIFICATION.md) · [双人分段练习](Versus/Keyboard/Practice.zh-CN.md)

**只想玩游戏，解压 Windows 游戏包即可。** 这一包给希望复查输入、物理和计时的同学。游戏与下列测试可以离线运行。命令使用 Windows PowerShell 5.1 或 PowerShell 7、完整 JDK 17 或 21。图形检查还需要 OpenGL 驱动和可用的桌面会话。

## 三分钟试试

把游戏包和本包分别完整解压，在本说明所在目录打开 PowerShell。假设上一层有名为 `CUTLINE` 的游戏文件夹。通过 GitHub 下载时，游戏文件夹通常叫 `perspicacous-windows`，把下面第一行换成 `$app = '..\perspicacous-windows\app'` 即可。保留 `app` 同级的 `Challenges` 文件夹。

```powershell
$app = '..\CUTLINE\app'
.\Versus\Display\Check-OneTick.ps1 -App $app -Output .\TickRun
```

打开 `TickRun` 的 `zh` 或 `en`。对照两张 `target-` 截图，第 855 步和第 856 步之间只点了一次句号，练习目标从 3.942 秒变成 0.975 秒。[速查卡实验](Coaching/Desk/README.md)解释了怎样手动重现。

## 选一组检查

在同一窗口继续使用 `$app`。每次都换一个没有用过的输出文件夹。所有主脚本可附加 `-Jdk "C:\path\to\jdk"` 选择另一个含有 `bin` 文件夹的完整 JDK。游戏附带的运行时只用于游玩。

```powershell
.\Verify.ps1 -App $app -Output .\Solo -Full
.\Verify-Versus.ps1 -App $app -Output .\Split -Full
.\Aim\Verify.ps1 -Lib $app -Installed -Output .\AimRun
.\Drafts\Verify.ps1 -Lib $app -Output .\DraftRun
```

| 入口 | 对照依据与输出 |
| --- | --- |
| [Verify.ps1](Verify.ps1) | `-Suite Timing` 对比 42 条录像的定位和计时表。`-Suite SecondThrow` 验证第二投的准星。`-Suite Preview` 验证编辑、撤销、回看、接手和[一次受击的反例](Preview/README.md)。不指定 `-Suite` 会跑以上三组。`-Full` 增加完整绘制及高密度地图。 |
| [Verify-Versus.ps1](Verify-Versus.ps1) | 先核对公开版 JAR，再跑 [3,255 场录像组合](Versus/Clocks/RESULTS.md)与[键盘验证](Versus/Keyboard/README.md)。`-Full` 另跑隐藏窗口、两种语言的单步实验和[七档画幅](Versus/Display/Drill-Checks.md)。可选 `-Waveforms` 用 Python 3.10 以上、NumPy 和 FFmpeg 检查 573 组离线混音。需使用 `python` 命令或以 `-Python` 指向解释器。 |
| [Aim](Aim/README.md) | `-Installed` 直接读取本次发布的主游戏和工坊。检查急转、压住开火、切换焦点、回放与指针轨迹。最后的指针检查使用附带的 `Controls.java` 和虚拟指针。 |
| [Drafts](Drafts/README.md) | 用专用临时存档模拟写入失败与地图恢复，检查标记移动和导出兼容性。 |

如果另有完整项目源码，使用 `.\Workshop\Verify.ps1 -Project ..\source -Lib $app -Output .\MazeRun`，把 `..\source` 替换为包含 `workshop\src` 的仓库根目录。脚本重新编译工坊，重录六张初始图，验证 3,072 张生成图和 6,144 张改图。[方法和报告](Workshop/README.md)中有两版 JDK 的记录。想单独跑双人模式的持续切换，请看[长测说明](Versus/Shift/README.md)。

## 录像和实验数据

- [Media](Media/README.md) 配合[对手录像包](https://github.com/superboynick/perspicacous/archive/refs/heads/rivals.zip)，逐帧对照 24 段影片的计时和输入。另见 [Coaching](Coaching) 下的五个独立键盘实验，各自解压后看里面的 README。
- [Keys-Only](Coaching/Keys-Only)、[No-Footpath](Coaching/No-Footpath) 和 [Versus](Coaching/Versus) 是三部教学短片的原始记录。影片和录制源码在[教学包](https://github.com/superboynick/perspicacous/archive/refs/heads/lessons.zip)。
- [CUTLINE-Measurements.zip](CUTLINE-Measurements.zip) 是早期 `61ae786` 构建的帧时间实验。解压到独立目录后打开 `index.html`。里面的耗时包括渲染和图形同步，不含显示器扫描和实际鼠标延迟。
- 随机生成图、精确时长、内存峰值和 PNG 内容可能随环境改变。遇到哈希差异，先对照版本，再检查表格和实际轨迹。修改过源码的版本可直接使用 `Versus` 下的独立脚本。不要把自己的游戏存档当作输出目录。

## Which files do I need?

Download the [Windows build](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip) to play. The checks in this folder are optional. They use private profiles and in-process inputs. Run the examples here in Windows PowerShell 5.1 or PowerShell 7 with a JDK 17 or 21 installation and working OpenGL. In each example, set `$app` to the extracted game's `app` folder and choose a **new** output folder. With GitHub's default folder names, use `$app = '..\perspicacous-windows\app'`. Use `-Jdk` to pick a JDK.

Start with the two-language [one-tick case](Coaching/Desk/README.md). `Verify.ps1` covers solo timing, throws and editor previews. `Verify-Versus.ps1` compares the game fingerprints, two-player schedules and keyboard reports. Its default run is headless. Turn on `-Full` to exercise graphics. Optional `-Waveforms` also needs Python 3.10+, NumPy and FFmpeg. For a custom build, use the individual [Clocks](Versus/Clocks/README.md), [Keyboard](Versus/Keyboard/README.md) and [Display](Versus/Display/Drill-Checks.md) probes. `Workshop\Verify.ps1` also takes `-Project` pointing to the full source tree.

A passing run checks the recorded inputs and the specified state transitions. For physical keyboard rollover try **F1** with both players in the VERSUS lobby. Actual mouse latency, accessibility, difficulty and comfort need human testing.

## 版本 / Builds

The Windows package tested here is [9825fe0](https://github.com/superboynick/perspicacous/tree/9825fe08e35d233f4bce87b9782fdd378d9fc71b). Check [the three JAR fingerprints](Game.sha256) inside its `app` folder. The game source corresponds to [c0c37be](https://github.com/superboynick/perspicacous/commit/c0c37be256ddc74f8c1eb0cef8bb9a09f3b02683). The older in-development traces inside `Aim` and the measurement ZIP keep their own build IDs. The matched-release aiming logs are [clicks](Aim/logs/installed-21-log.txt), [guides](Aim/logs/installed-21-route-log.txt) and [pointer movements](Aim/logs/installed-21-pointer-log.txt).

[文件清单 / Checksums](SHA256SUMS.txt) · [复查文件 / Verify file integrity](integrity.py)

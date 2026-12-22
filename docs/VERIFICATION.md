# 差一个物理步，会从哪儿重跑？

先用同一条路线亲手试一下。解压 [Windows 版](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip)，打开 `Versus.exe`。旁边可以放一张[操作速查卡](CUTLINE-Desk.pdf)。A4 横向双面打印，中文选第 1、2 页，英文选第 3、4 页，沿短边翻页。

1. 在选关页按 **2 → F6**。示范停在雪盲第一关，左路刚击落第四架无人机。按 **B**，读倒计时上方的「左路原用时」。
2. 按 **Backspace** 回到录像。在主键盘上点一下英文句号 **.**，再按 **B**。同一条路线，这次会练哪一次命中？
3. 再按 **Backspace**，点一下英文逗号 **,** 返回前一步，按 **B** 验证。

| 左路回放位置 | 练习终点 | 起止物理步 | 原用时 |
| --- | --- | --- | --- |
| 855 | 累计击落 4 架 | 382 到 855 | 3.942 秒 |
| 856 | 累计击落 5 架 | 855 到 972 | 0.975 秒 |

[选段代码](../versus/src/main/java/bell/TwinDrill.java)用 `head > until` 判断是否超过段尾。恰好命中的那一步仍在本段，下一步才换段。两名玩家都会拿到所选段的相同起始状态。前进一步就改变了练习目标，原录像的总用时保持不变。

下载[离线课堂包](https://github.com/superboynick/perspicacous/archive/refs/heads/classroom.zip)，在包里的 [VersusLab.java](../tools/classroom/VersusLab.java) 把 `from` 从 `2` 改成 `3`，保留 `to = 4`。运行 `.\Lab.cmd split`。两个数组下标分别指向第四、第五次命中。

| 路线 | 击落顺序 | 物理步数 | 用时 |
| --- | --- | --- | --- |
| Push | 5 → 4 | 972 − 855 = 117 | 0.975 秒 |
| Rookie | 4 → 5 | 1,508 − 1,123 = 385 | 3.208 秒 |

两段相差 268 步。Java 的 `268 / 120` 进行整数除法，结果是 `2`。实验程序先把步数转为 `double`，每秒按 120 步计算，保留三位小数得到 **2.233 秒**。两条路线在第四次命中时的位置、装备和朝向可能不同。这个例子比较两段录像的实际用时，不能单独证明换顺序必然能省这么多时间。

## 自己跑一次检查

想核对发行版，可以下载[独立复验包](https://github.com/superboynick/perspicacous/archive/refs/heads/verification.zip)。同时解压 Windows 游戏包和复验包，在复验包里打开 PowerShell。下面的脚本会重现上面的两步操作，分别保存中英文版共八张截图。第二次运行请改用新的输出目录。[复验说明](https://github.com/superboynick/perspicacous/tree/verification)中也有三种玩法、工坊、分屏和按键实验。

```powershell
.\Versus\Display\Check-OneTick.ps1 -App ..\perspicacous-windows\app -Output .\TickRun
```

用 JDK 17 或 21，在完整源码根目录运行。首次运行 Gradle 需要下载依赖。图形测试会开隐藏窗口，需可用的 OpenGL 环境。

```powershell
.\gradlew.bat check checkWorkshop checkVersus
.\gradlew.bat verifyGraphics verifyWorkshop verifyVersus
.\gradlew.bat verifyEndurance -PenduranceFps=8 -PenduranceMinutes=10
```

只想在离线课堂包里检查单人玩法，可以运行 `.\Lab.cmd test`。图形检查分别用 `.\Lab.cmd --check`、`.\Lab.cmd workshop-check` 和 `.\Lab.cmd versus-check`。完整命令见[课堂导览](CLASSROOM.md)。

## 发布前怎样测

下表合并了源码单元测试和独立的发行版检查。各行有各自的输入和判定条件。比如同一关可以在多次重试里重复通关，不能用次数推断关卡数量。

| 场景 | 做法和结果 |
| --- | --- |
| [快速转身](FEEL.md) | 在 30、60、120、144、165、240、360 Hz 七种显示调度下注入 9,600 次点按后转头。全部命中预定目标，其中 2,688 次在点按和模拟之间又读到了输入。 |
| 单人计时 | 对比 42 份录像、1,886 次定位操作。201 次通关、66 次模拟卡顿、24 场轮流竞速和 24 次重赛打平，核对了 474,746 个活动计时样本。 |
| [工坊地图](WORKSHOP-LAB.md) | 6 个槽位各生成 512 关。3,072 关都能按规划录像抵达出口。另对 6,144 张草稿做随机修改，6,140 张仍有地面路线。其余 4 张可在游戏中用其他动作尝试，见[四条实机路线](https://github.com/superboynick/perspicacous/tree/lessons/Workshop)。 |
| 工坊恢复 | 216 次重启均找回原稿。72 次刻意阻止写入时，旧内容保留。对地图标记检查 8,320 个起点和终点。 |
| [双人比赛](../versus/README.md) | 89 条录像在同一关组成 376 种有方向的不同路线配对，再加 89 个同路线对照。每组跑七种调度，共 3,255 次，插入 16,404 次卡顿，检查 26,040 次定位。 |
| 双人练习 | 338 个分段在三种调度下各跑一次，共 1,014 场、2,028 条玩家轨迹，完成步都与录像一致。双方可以自由改变视角。 |
| 分屏显示 | 同一台 Windows 电脑使用 JDK 17、21，在七种画幅下各绘制 23,576 帧。每次各取 307 张 PNG，对应文件逐字节相同。 |
| [对手录像](https://github.com/superboynick/perspicacous/tree/rivals) | 24 段录像完整解码，共 30,006 帧。逐帧读出的主计时与物理步一致。 |

**一次停测的原因。** 工坊测试在第 209 次换图时遇到地图 `07BE43`。原测试把所有成功示范都当成无伤通关。重新载入这张图，JDK 17 和 21 都在第 1,953 步到达出口，中途各受击一次。独立模拟和游戏回放的受击次数、轨迹点、分段时刻完全相同。现在随机图逐条与独立模拟对照，初始图和专家示范仍要求无伤。这张图保留为回归用例。

这些实验使用程序内的虚拟输入和单独存档。它们检查的是模拟、记录和显示的一致性。物理键盘能同时识别哪些键，请在双人选关页按 **F1** 实测。真人操作体验、鼠标硬件延迟和其他机器上的帧率需要另行观察。

## Windows 版本核对

游戏代码对应 [c0c37be](https://github.com/superboynick/perspicacous/commit/c0c37be256ddc74f8c1eb0cef8bb9a09f3b02683)，可核对[这次发布的 Windows 目录](https://github.com/superboynick/perspicacous/tree/9825fe08e35d233f4bce87b9782fdd378d9fc71b)。完整解压后在启动器所在目录运行 `Get-FileHash .\app\*-1.0.0.jar -Algorithm SHA256`。

| 文件 | SHA-256 |
| --- | --- |
| `cutline-1.0.0.jar` | `7ba22864b66a43b4245e3a9392d2cb5fce89cd4c14436e4379a0b2e5dfdea6be` |
| `workshop-1.0.0.jar` | `08870d3890df591002aef3220aef96156054121cb49b89f39112a90c5ff2b2be` |
| `versus-1.0.0.jar` | `accfb2e8f463e8b829914f763fc8a0f4678b588aecad020083bfa8fedb6c4b3c` |

## Try the boundary in English

Open `Versus.exe`, press **2 → F6 → B**, and read the left time. Press **Backspace**, tap **period** once and press **B** again. At tick 855 the current hit still belongs to the previous leg. Tick 856 selects the next one. The target switches from 3.942 s to 0.975 s. Both players get the same starting state for each attempt.

The [desk guide](CUTLINE-Desk.pdf) has English pages 3 and 4. In the classroom ZIP, set `from = 3` and `to = 4` in `VersusLab.java`, then run `.\Lab.cmd split`. Compare the fourth and fifth hits in the two recordings. The gap is 268 ticks, or about 2.233 s at 120 Hz. Use floating-point division to preserve fractions of a second.

The [standalone release checks](https://github.com/superboynick/perspicacous/tree/verification) automate this experiment in both languages. The verification folder also contains the input, clock, graphics and audio comparisons and the source for the printed guide.

# CUTLINE 迷宫工坊复核

这套测试从 Java 源码编译工坊逻辑，用发行版的操作和物理代码在后台重跑。测试只在进程内模拟键鼠。没有窗口、音效或桌面输入采集，也不访问玩家存档。

## 在 Windows 上重跑

准备 JDK 17 或 21、含 `workshop/src` 的项目源码，以及 Windows 版 CUTLINE 的 `app` 目录。解压后在本说明所在目录打开 PowerShell。下例假设源码放在 `..\..\source`，游戏在 `..\..\CUTLINE`。按实际位置调整路径。

```powershell
.\Verify.ps1 -Project ..\..\source -Lib ..\..\CUTLINE\app -Output .\check-01
```

- `-Project` 指向包含 `workshop` 的项目根目录。`-Lib` 对应含 `cutline-1.0.0.jar` 和依赖的目录。游戏与本套件并排放置时可以省略 `-Lib`。
- 用 `-Jdk` 指定 JDK 根目录或 `bin` 目录。省略时使用系统路径中 `javac.exe` 所在的 JDK。
- `-Output` 选一个新目录。省略时会在当前目录新建一个带时间戳的目录。脚本把编译文件、独立测试存档、重录结果和 `report.txt` 放进这里。看到 `PASS - Workshop verification completed.` 表示全部通过。

编译和运行都将新生成的 `classes` 和源码的 `workshop/src/main/resources` 放在发行版 JAR 之前。[加载检查](checks/Origins.java)会核对工坊类、11 个挑战资源和游戏本体各自的实际来源。`app` 里已有 `workshop-1.0.0.jar` 也能照常验证。

## 本次结果

[查看 JDK 17 报告](JDK-17.log) · [查看 JDK 21 报告](JDK-21.log) · [六张初始图汇总](reference/summary.csv)

| 检查 | 两个 JDK 各自完成的验证 |
| --- | --- |
| 工坊自带测试 | 草稿、并发保存、寻路、试跑、回放文件与挑战地图全部通过 |
| [按键和轨迹](checks/KeysReplay.java) | 6 张初始图无伤，10,435 个物理步，25 个文件与参考记录逐字节相同 |
| [生成地图](checks/Stress.java) | 6 个槽位 × 512 个种子，3,072 局全部通关，5,425,887 步。原地按住 F 和 G 均在第 23 步破印 |
| [随机改图](checks/Mutations.java) | 6,144 张草稿各尝试 12 次编辑，6,140 张有步行路线且能完整回放，4 张没有连通的地面路线 |
| [示范和竞速](checks/Integration.java) | 162 局示范、18 次幽灵选择、1,000 次连续请求替换，观看示范不写个人纪录 |
| [手工挑战](checks/ChallengeRuns.java) | 48 次键盘通关、18 次中途练习、4,908 个回看位置。18 条专家路线和 8 个样例与重录文件逐字节相同。六套测试存档都能重载全部四枚挑战标记 |

两版 JDK 都分别测过含工坊 JAR 和仅含游戏本体与依赖的目录。报告中的耗时会随设备负载变化，模拟帧数不代表画面帧率。没有地面路线时，玩家仍可尝试跳跃或钩索。

## 从第一张图看一次按键

对照[地图](reference/01.txt)、[按键](reference/01-keys.csv)、[位置](reference/01-positions.csv)和[事件](reference/01-events.csv)。第 0 帧按下 F 和 G，锁定正前方的封印。第 23 步破印，第 91 步射穿木障，第 197 步解锁出口。第 199 步化魔，随后两次冲刺，第 368 步抵达钟门，用时 3.067 秒。

`*-keys.csv` 从第 0 帧起每秒记录 60 次，`dx` 和 `dy` 是默认灵敏度下的整数鼠标增量。`*-positions.csv` 和 `*-events.csv` 以每秒 120 个物理步记录，首步编号为 1。脚本比较参考文件的原始字节，请保留 `reference` 目录的换行格式。

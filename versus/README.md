# CUTLINE VERSUS · 同屏竞速

同一台电脑、两个第一人称视角、18 关。按 **1 / 2 / 3** 选终钟、雪盲、断层。左右选关，上下选玩法，按回车进入。**F1** 试键，**F2** 中英文，**F4** 切换左右和上下分屏，**F5** 调画质、灵敏度与声音，**F11** 全屏。

## 和同学跑一局

1. 先按 **3** 选断层第一关。按 **F1**，两人一起按住起步键，检查左右两栏是否同时亮起。按 **Esc** 关闭。
2. 选择「双人同跑」，按回车。等倒计时出现，P1 按住 **W + 空格**，P2 按住 **I + 英文逗号**。
3. 每过一道门，P1 点 **E**，P2 点 **O**。等顶部数字从 1/6 变到 5/6，分别点五次，每次都要松开。如果键盘漏键，点 E 或 O 时短暂松开 W 或 I。冲线前保持前进和跳跃。
4. 结算按左右选分段。按空格从该段较早的一人到达前一秒开始慢放，或按 **V** 同步回看整局。按回车再来一局。

| 操作 | P1 | P2 |
| --- | --- | --- |
| 前进、后退 | W、S | I、K |
| 左转、右转 | A、D | J、L |
| 左移、右移 | Z、X | N、M |
| 抬头、低头 | T、B | ↑、↓ |
| 跳跃、滑铲 | 空格、C | 英文逗号、斜杠 |
| 冲刺 | 左 Shift | 右 Shift |
| 开火 | F | 英文句号或分号 |
| 钩索、投掷 | G | 回车或英文单引号 |
| 化魔、回收、复位 | E | O |
| 掉头 | Q | U |

终钟第一关按住 **F + G** 和 **句号 + 回车**，打碎正前方的封印。攒满能量，再按 **E / O** 化魔。雪盲第一关按住 **W + G** 和 **I + 回车**。翻上横木后松开，停稳向左转，等金色双箭头出现时再投。雪盲第四关先用 **W + C** 和 **I + 斜杠** 滑过横木。断层里开火键也能跳，投掷键也能突进。

双人模式有上下瞄准辅助。横向转向由你控制，手动上下看可暂时接管俯仰。**Tab** 按住看双方地图。**Esc** 两边一起暂停。双人比赛中按两次 **R** 重新发令。若已有一人冲线，按 **Esc → End** 可提前结算，另一人显示 DNF。

## 自己练习

- **单人追幽灵**　B / G 换对手。左侧按主游戏默认键位使用 WASD、鼠标、空格、Shift、E。右侧显示对手的第一视角。按 R 直接重来。把一条 `.ctape` 拖进选关页可挑战同学。
- **双录像对比**　左边按 Q / E 换路线，右边按 B / G 换路线，S 互换。按 V 快速看当前配对。也可以把同一关的两份 `.ctape` 一起拖入选关页，再按回车。
- **回看**　空格暂停，左右键移动一秒，上下键改速度，A / D 跳到上一处或下一处分段，逗号和句号移动 1/120 秒。I 显示操作，`[` 和 `]` 跳到前后动作。入门与进阶录像带有真实的双人键位表，其他录像显示游戏接收到的动作。H 隐藏回放控制。
- **导出**　结算按 X 将成功完赛的真人输入导出到 `~/.cutline/versus/races/P1` 和 `P2`，按 O 打开。单人版和同屏版都能读这些文件。游戏不会自动上传。长于 15 分钟的单次操作不生成录像。

正式对局从发令计时，包含起步等待。导出的录像沿用单人模式的计时，从第一次有效动作开始。回看当前比赛时会保留两人的等待时间。显示到毫秒，两方用时相同即平局。失败和卡顿会影响成绩，倒计时和暂停不计入。单人最佳、连跑计时和工坊地图均独立保存。

## Two players, one keyboard

Run `.\gradlew.bat versus` from the repository root. Press **3**, then **Enter**. During the countdown hold **W + Space** for P1 and **I + comma** for P2. Tap **E / O** once after each of the first five gates. If either player's keys stop registering, release W / I briefly while tapping the third key. Check both sets of keys on **F1**. **F2** changes language. **F4** switches between stacked and side-by-side cameras.

Race a recording with keyboard and mouse or drop two completed runs of the same course on the selection screen. Choose **Compare two runs**, set the left lane with **Q / E**, the right with **B / G**, then start with **Enter**. Press **Space** to pause, **I** for actions and the brackets for action changes. Each lane simulates its own course. **X** on the finish screen exports completed human runs. Exports start at first input. The two clocks on the results screen also count reaction time.

## Java

```powershell
.\gradlew.bat versus
.\gradlew.bat checkVersus
.\gradlew.bat verifyVersus
.\gradlew.bat versusJar
```

The input tables under [Relay](src/main/resources/versus/Relay) use a one-based step number. [ReplayKeys](src/test/java/bell/ReplayKeys.java) rebuilds the two sets of simulated keyboard recordings through the game controls. [TwinRace](src/main/java/bell/TwinRace.java) owns the two clocks. [TwinView](src/main/java/bell/TwinView.java) draws both 3D cameras. [Artwork and icon](ART.md).

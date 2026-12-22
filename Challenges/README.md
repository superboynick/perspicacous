# 三封挑战书

打开 `Workshop.exe`，按 **J**，选一张挑战图。三张图都能只按 `WASD` 走完。和同学赛一次，再展开下面的捷径。想逐步看按键，可以选[八条键盘路线](Routes.md)中的任意一条。

| 地图 | 给对手的挑战 | 步行格数 → 允许破门 | 只走路 | 工坊示范 | 键盘跑法 |
| --- | --- | ---: | ---: | ---: | ---: |
| [01 钥匙孔](01-Keyhole.maze) | 只用冲刺和射击 | 12 → 4 | 4.625 秒 | 0.550 秒 | **0.217 秒** |
| [02 岔路](02-Fork.maze) | 两种顺序都要赢过示范 | 31 → 23 | 12.175 秒 | 4.808 秒 | **2.892 秒**破门，**4.517 秒**保门 |
| [03 天际线](03-Skyline.maze) | 一枪不开，撞倒两名守卫 | 53 → 43 | 19.775 秒 | 10.650 秒 | **3.683 秒** |

## 导入与竞速

1. 在工坊编辑器按 `1` 到 `6` 选槽位。要保留原图，可先按 `X` 导出副本。
2. 按 **J** 选图，或一次拖入一个 `.maze` 文件，按回车确认替换当前布局。也可以拖入 `.mazerun` 挑战。它会提示要使用的槽位和目标时间。按 `Z` 可撤销地图修改。
3. 按 **I** 打开复盘。按 **1** 选普通示范，**2** 选高手，**3** 选拖入的对手，**4** 选本机最近一条完整录像。灰色条目表示还没有这类录像。按 **B** 从当前步接手练习，按 **G** 从起点挑战。
4. 编辑页按回车亲自试跑，或按 **V** 看当前路线，按 **G** 挑战。**R** 重试，退格键回编辑器。结算时按 **X** 可以把通关录像导出给同学。

挑战书记录四个目标。钥匙孔需要使用冲刺和射击，不能再使用其他动作或方向移动。岔路的两种封印顺序各算一个，天际线需要零开火并撞倒两名守卫。只有在原布局下从起点跑到终点才计入。导入、观看和接手练习都不会解锁目标。四个标记与六个槽位的独立计时分开保存。

比赛中默认用 `F` 开火、`G` 出钩、`Q` 掉头、`Shift` 冲刺、`E` 化魔。用 `G` 进比赛后先松手，再按一次才能出钩。地图顶端是出生时面朝的方向。

<details>
<summary><strong>01 钥匙孔 · 钟门在封印前面</strong></summary>

站在起点，保持原来的朝向，**同时按住 Shift 和 F**，不用按 W。第一枪打碎木障，冲刺带你向前。第二枪穿过钟门击中后面的封印，再过 3 个物理步就通关了。

想只开一枪？先按 Shift 撞碎木障，约 0.08 秒后再按 F。两种跑法都用时 26 步，约 0.217 秒。

</details>

<details>
<summary><strong>02 岔路 · 先拿哪边的封印？</strong></summary>

开跑前用方向键转向一侧，看准走廊尽头的青色封印。原地转头不计时。

1. 按住 `W + F`，点一次 `G`。第一枚封印一碎，就点 `Q + Shift` 掉头反冲，继续按住 W 和 F。
2. 回到起点附近，再点 `G` 钩向另一端。等第二枚封印碎掉、快到墙边时，松开 W 和 F，按 `E` 化魔。

- **先右后左**。此时面朝地图左侧，按住 `D` 沿左边直廊横移，连续冲刺撞穿三扇木门。实测 2.892 秒。
- **先左后右**。此时面朝地图右侧，按住 `A` 沿右边直廊横移。吃到右上角的补给后改按 `S`，沿顶边倒退冲刺到钟门。实测 4.517 秒，三扇木门都完好。

两条路线的前半段共用一套节奏。实测在开跑约 0.40 秒时掉头、1.07 秒时出第二钩、1.67 秒时横移化魔。化魔后每隔约 0.37 秒点一次 Shift。先右后左的路线少按几次也能赢，实测只在掉头时冲刺一次，用时 4.175 秒。

</details>

<details>
<summary><strong>03 天际线 · 两环、两印、四门</strong></summary>

全程保持初始视角，按住 `W`。起步点 `G` 钩上第一枚高环，越过矮墙。飞到最高处附近时再点 `G`，借第二枚高环越过两格高台。第二钩可以先试开跑后约 0.67 秒。如果掉在高台前，退回第一枚高环下方，从右侧绕过去也能继续。

**先练两钩**。落地后一直向前跑，碰到两枚封印再按 `E`。化魔后直穿四扇木门，撞倒两名守卫。全程不用开火和冲刺，实测 5.592 秒。

**再练四钩**。落地后钩第一枚封印，拿到后立即再钩第二枚。能量满了同时按 `E + Shift`，随后再点两次 Shift。实测 3.683 秒，四次出钩和三次冲刺的节奏如下。

| 开跑后 | 按键 |
| --- | --- |
| 0、0.67 秒 | 各点一次 G，依次钩住两枚高环 |
| 1.83、2.10 秒 | 各点一次 G，依次钩住两枚封印 |
| 2.67 秒 | E + Shift |
| 3.05、3.43 秒 | 各点一次 Shift |

</details>

## 成绩怎么算

步行格数按上下左右走完全部封印和钟门计算，允许破门的格数仍按地面路线计算。计时从第一次有效动作开始。岔路的 2.892 秒对应先右后左，保住木门的目标是跑进 4.808 秒。

六个槽位都已用程序模拟默认键盘输入复核，每秒读取 60 次按键、推进 120 个物理步。三张图的纯步行和上面列出的键盘跑法都无伤通关。示范与键盘成绩仅供挑战，欢迎刷新。

## Play in English

Launch `Workshop.exe`, press **L** for English and **J** for the three maps. The four goals are dash and fire only on Keyhole, beat 4.808 seconds in each seal order on Fork, and knock down both guards without firing on Skyline. Only complete runs from the start on the original layouts count.

Drop any of the eight `.mazerun` files onto the editor. Check the slot and confirm. Press **I** for a synchronized view of the map, controls and 3D scene. Select **1** for the guide, **2** for the expert, **3** for the imported run or **4** for your last recording. **Space** plays, comma and period step, **B** lets you take over for practice. **G** starts a race against the selected ghost. In a race use **R** to retry and **Backspace** to leave. On a successful finish **X** exports the map and inputs together.

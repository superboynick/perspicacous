# CUTLINE · Java classroom edition

Build the game from source, change a maze and race on one keyboard. This CSA project was made with AI assistance. The offline kit includes all 18 courses, the maze editor, split-screen races, source code and libraries. Extract it to a writable folder and open a terminal there. Use JDK 17 or 21. The [Windows player](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip) includes Java for anyone who just wants to play.

完整解压到可写文件夹后，在该文件夹打开终端。需要已安装 JDK 17 或 21，能运行 `java` 和 `javac`。每条命令都会重新编译所需的 Java 源码，各自输出到 `out` 下的独立目录。首次运行也无需联网。

| Task / 任务 | Windows PowerShell | macOS or Linux |
| --- | --- | --- |
| Compare maze paths / 比较两条最短路 | `.\Lab.cmd maze` | `sh lab.sh maze` |
| Measure steps and shots / 测步数和射击时机 | `.\Lab.cmd paths` | `sh lab.sh paths` |
| Compare two hit orders / 比较命中顺序与分段时间 | `.\Lab.cmd split` | `sh lab.sh split` |
| Edit and race / 启动迷宫工坊 | `.\Lab.cmd workshop` | `sh lab.sh workshop` |
| Race side by side / 同屏竞速 | `.\Lab.cmd versus` | `sh lab.sh versus` |
| Play / 启动主游戏 | `.\Lab.cmd` | `sh lab.sh` |
| Test all courses / 检查所有关卡 | `.\Lab.cmd test` | `sh lab.sh test` |
| Check game graphics / 隐藏自检主游戏 | `.\Lab.cmd --check` | `sh lab.sh --check` |
| Check editor graphics / 隐藏自检工坊 | `.\Lab.cmd workshop-check` | `sh lab.sh workshop-check` |
| Check split-screen graphics / 隐藏自检同屏竞速 | `.\Lab.cmd versus-check` | `sh lab.sh versus-check` |

## Classroom saves / 课堂存档

This kit keeps its profile in `classroom-data/.cutline` inside the extracted folder. The editor uses its `workshop` subfolder. Split-screen settings and exported runs go under `versus`. Earlier classroom builds used the regular player profile in your home folder. Those records stay there. Back up `classroom-data` before replacing the kit.

本版把课堂成绩和设置保存在解压目录的 `classroom-data/.cutline`，工坊草稿和成绩在其 `workshop` 子目录，同屏设置和导出的录像在 `versus` 子目录。早期课堂包若有成绩，仍保存在用户主目录的 `.cutline` 中，与正式版共用。本版不会自动迁移它们。更换课堂包前，请备份 `classroom-data`。

## A three-minute experiment

1. Run the maze command. Look for the row containing `A`, `B` and the wooden gate `%`. Read the two maps side by side. Count each step along the trail of stars from A to B.
2. Open `MazeLab.java`. Predict what will happen if the program breaks a gate one tile to the left. Change `game.breakGate(9, 19)` to `game.breakGate(8, 19)` and run the same command again.
3. The first run prints `16 → 16 → 12`. The middle reading uses the old distance table. The next search takes the new path. Column 8 was already open, so the edited version prints `16 → 16 → 16`. Restore the 9 when finished.

The actual search is in `src/main/java/bell/game/Navigation.java`. The level is in `src/main/resources/maps/03.txt`. Predict how the number of queue entries changes when a wall opens. Check the code before assuming the search stops at B.

中文讲解见 [Java 课堂导览](docs/CLASSROOM.md)。先算一次从 A 到 B 的距离，打开木障后先读旧结果，再更新搜索。试着解释为什么删掉一格障碍能少走四格路。这个实验直接使用游戏的 Java 迷宫逻辑，只需要终端。

## Can a shortcut save time?

Run `paths` to compare the first workshop map with three single-tile edits. The two columns count grid steps with the gates intact and broken. A second experiment holds fire for 23 physics ticks, first with a hook, then without. Read the last column to see when the first seal breaks. In [WorkshopLab.java](WorkshopLab.java), try changing `edit(draft, 9, 7, '.')` to `edit(draft, 9, 6, '.')`. Predict the first edited route before running `paths` again.

打开 [迷宫工坊实验](docs/WORKSHOP-LAB.md)，把讲义里的 `Workshop.exe` 换成上表的 `workshop` 命令。按 **1** 选「双院回廊」，用 **Tab** 切换路线。先猜每次只改一格会省几步，再用 `paths` 核对。终端实验每次都从种子 42 重新建图，不读取已保存的草稿。

初始图步行 **26** 格，破障后 **16** 格。后半段每行依次是「物理更新次数、射击次数、封印数」。带钩索时 `#22 1 0` 到 `#23 2 1`，去掉钩索后第 23 次更新为 `#23 2 0`。两次都开了两枪，为什么只有一次命中？从 [Run.step](src/main/java/bell/game/Run.java) 和 [Aim](src/main/java/bell/game/Aim.java) 找线索。

## Which drone comes fourth? / 第四次命中的是几号机？

1. Run `split`. [VersusLab.java](VersusLab.java) reads [the two Lift Pass routes](versus/src/main/resources/versus/Relay/Splits.tsv) into two arrays. Each row holds a drone ID and a clock tick. Index 2 means the third hit.
2. From index 2 to 4, Push hits **3 → 5 → 4** in 590 ticks. Rookie hits **3 → 4 → 5** in 886. Subtract first, then divide by 120. The gap is **296 ticks, or 2.467 s**. Why can subtracting the rounded seconds give a different answer?
3. Change `from = 2` to `from = 0` and `to = 4` to `to = 2`. Predict the gap and rerun `split`. Both routes now show **1 → 2 → 3**, with a gap of **240 ticks**. How much of the lead existed before the order changed?

运行 `split`。数组下标从 0 开始，每行保存无人机编号和命中时的物理步数。下标 2 到 4 比较第三次到第五次命中。进阶路线 **3 → 5 → 4** 用了 590 步，入门路线 **3 → 4 → 5** 用了 886 步。先相减再除以 120，进阶快 **2.467 秒**。如果先把两个秒数各自保留三位小数，结果会差多少？

打开 [VersusLab.java](VersusLab.java)，把 `from` 和 `to` 分别改为 `0` 和 `2`，再运行 `split`。两边顺序都是 **1 → 2 → 3**，进阶已经快了 **240 步**。想想走位、出手时机和命中顺序各自会怎样影响成绩。

Run `versus`, press **2** then **F6** and look at tick **855**. Push has just hit drone 5. Rookie is still lining up drone 4. Space loops the clip at half speed. Use **B** or **N** to race together from the left or right segment's start. For [controls](docs/VERSUS.txt), use the `versus` command in place of `Versus.exe`.

运行 `versus`，按 **2** 再按 **F6**。第 **855** 步，左侧刚打中 5 号机，右侧还在向 4 号机转向。按空格半速循环。按 **B** 或 **N**，两个人就能从左路或右路的同一分段起点实跑。详见[同屏键位](docs/VERSUS.txt)，其中的 `Versus.exe` 在课堂包里用 `versus` 命令启动。

## Take turns in the main game / 主游戏轮流赛

Run `.\Lab.cmd` or `sh lab.sh` without arguments. Choose **2** then **1** for the snow course. Hit **F1** to see controls, **R** to restart, **L** for Chinese or English. For two people, highlight a course, press **J** then Enter, and pass the keyboard after the first clear. A local duel leaves personal records unchanged.

从上表的「启动主游戏」命令进入，按 **1 → 3** 可试验 `MazeLab.java` 中的木障。按住 **Tab** 看地图。双人轮流比赛时，先选一个世界，把选框移到目标关卡，按 **J** 再按回车。选关时按 **V** 看示范，按 **I** 显示操作。试试[六个分段练习](docs/DRILLS.md)。其他操作见 `docs/PLAY.txt`。

The game, editor, split-screen races and their three graphics checks require a desktop OpenGL driver. All three checks run hidden and silent. The `maze`, `paths`, `split` and `test` commands need only a terminal. Verified on Windows x64 with JDK 17 and 21. The macOS and Linux launch paths have not been tested on those systems.

`maze`、`paths`、`split` 和 `test` 只需终端。主游戏、工坊、同屏竞速及三项隐藏自检需要桌面 OpenGL 驱动。已在 Windows x64 用 JDK 17 和 21 验证，macOS 与 Linux 尚未实机测试。

[Project and design notes](https://github.com/superboynick/perspicacous) · [Classroom download](https://github.com/superboynick/perspicacous/archive/refs/heads/classroom.zip)

The `lib` directory contains 56 third-party JARs. Their checksums and license texts are in `notices`.

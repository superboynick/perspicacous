# CUTLINE · Java classroom edition

Build the game from source, change a maze and test what happened. This CSA project was made with AI assistance. The offline kit includes The Well, 18 original courses, the maze editor, the code and the libraries. Extract it to a writable folder and open a terminal there. Use JDK 17 or 21. The [Windows player](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip) includes Java for anyone who just wants to play.

**双机竞速**　在标题按 **N**，选择断层的六条赛道。配置好中继的房主按回车建房，按 **C** 复制邀请。另一台电脑按 **N → Ctrl+V → 回车** 加入。双方按回车准备。只有终点门必须通过。联机成绩独立结算，离线练习保留全门纪录。[自建中继 / Set up a private relay](https://github.com/superboynick/perspicacous/tree/main/tools/relay)

按回车进入[锁魂井](docs/WELL.md)，按 W 踩下方守卫、接枪。左侧是月刃，右侧是手枪。标题页按 1，用 Q / E 切换六条示范，V 观看，B 从回放接手练习。标题页按 Tab 进入原有的 18 关。

Press Enter to play [The Well](docs/WELL.md). Run straight ahead to stomp the first guard and catch the pistol. Choose Tab at the title for the other courses.

完整解压到可写文件夹后，在该文件夹打开终端。需要已安装 JDK 17 或 21，能运行 `java` 和 `javac`。每条命令都会重新编译所需的 Java 源码，各自输出到 `out` 下的独立目录。首次运行也无需联网。

| Task / 任务 | Windows PowerShell | macOS or Linux |
| --- | --- | --- |
| Compare maze paths / 比较两条最短路 | `.\Lab.cmd maze` | `sh lab.sh maze` |
| Measure steps and shots / 测步数和射击时机 | `.\Lab.cmd paths` | `sh lab.sh paths` |
| Edit and race / 启动迷宫工坊 | `.\Lab.cmd workshop` | `sh lab.sh workshop` |
| Play / 启动主游戏 | `.\Lab.cmd` | `sh lab.sh` |
| Test all courses / 检查所有关卡 | `.\Lab.cmd test` | `sh lab.sh test` |
| Check game graphics / 隐藏自检主游戏 | `.\Lab.cmd --check` | `sh lab.sh --check` |
| Check editor graphics / 隐藏自检工坊 | `.\Lab.cmd workshop-check` | `sh lab.sh workshop-check` |

## Classroom saves / 课堂存档

This kit keeps its profile in `classroom-data/.cutline` inside the extracted folder. The editor saves drafts and workshop times in its `workshop` subfolder. Earlier classroom builds used the regular player profile in your home folder. Those records stay there. Back up `classroom-data` before replacing the kit.

本版把课堂成绩和设置保存在解压目录的 `classroom-data/.cutline`，工坊草稿和成绩在其 `workshop` 子目录。早期课堂包若有成绩，仍保存在用户主目录的 `.cutline` 中，与正式版共用。本版不会自动迁移它们。更换课堂包前，请备份 `classroom-data`。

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

## Try a race

Choose **1** then **1** for the first dungeon. Hit **F1** to see controls, **R** to restart, **L** for Chinese or English.

按 **1 → 3** 可在游戏里试验 `MazeLab.java` 中的木障。按住 **Tab** 看地图。选关时按 **V** 看示范，按 **I** 显示操作。试试[六个分段练习](docs/DRILLS.md)。其他操作见 `docs/PLAY.txt`。

The game, editor and both graphics checks require a desktop OpenGL driver. Both graphics checks run hidden and silent. The `maze`, `paths` and `test` commands need only a terminal. Verified on Windows x64 with JDK 17 and 21. The macOS and Linux launch paths have not been tested on those systems.

[Project and design notes](https://github.com/superboynick/perspicacous) · [Classroom download](https://github.com/superboynick/perspicacous/archive/refs/heads/classroom.zip)

The `lib` directory contains 56 third-party JARs. Their checksums and license texts are in `notices`.

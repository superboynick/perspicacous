# CUTLINE · Java classroom edition

Build the game from source, change a maze and test what happened. This CSA project was made with AI assistance. The editable kit includes all 18 courses, the code and the libraries. It runs offline with JDK 17 or 21. The [Windows player](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip) includes Java for anyone who just wants to play.

完整解压后在这个文件夹打开终端。需要已安装 JDK 17 或 21，能运行 `java` 和 `javac`。每条命令都会重新编译对应的代码，编译结果在 `out` 里。课堂包已附带依赖库，首次运行也无需联网。

| Task / 任务 | Windows PowerShell | macOS or Linux |
| --- | --- | --- |
| Compare maze paths / 比较两条最短路 | `.\Lab.cmd maze` | `sh lab.sh maze` |
| Play / 启动游戏 | `.\Lab.cmd` | `sh lab.sh` |
| Test all courses / 检查所有关卡 | `.\Lab.cmd test` | `sh lab.sh test` |
| Test rendering / 检查图形环境 | `.\Lab.cmd --check` | `sh lab.sh --check` |

## A three-minute experiment

1. Run the maze command. Look for the row containing `A`, `B` and the wooden gate `%`. Read the two maps side by side. Count each step along the trail of stars from A to B.
2. Open `MazeLab.java`. Predict what will happen if the program breaks a gate one tile to the left. Change `game.breakGate(9, 19)` to `game.breakGate(8, 19)` and run the same command again.
3. The first run prints `16 → 16 → 12`. The middle reading uses the old distance table. The next search takes the new path. Column 8 was already open, so the edited version prints `16 → 16 → 16`. Restore the 9 when finished.

The actual search is in `src/main/java/bell/game/Navigation.java`. The level is in `src/main/resources/maps/03.txt`. Predict how the number of queue entries changes when a wall opens. Check the code before assuming the search stops at B.

中文讲解见 `docs/CLASSROOM.md`。先算一次从 A 到 B 的距离，打开木障后先读旧结果，再更新搜索。试着解释为什么删掉一格障碍能少走四格路。这个实验直接使用游戏的 Java 迷宫逻辑，只需要终端。

## Try a race

Choose **2** then **1** for the snow course. Hit **F1** to see controls, **R** to restart, **L** for Chinese or English. For two people, highlight a course, press **J** then Enter, and pass the keyboard after the first clear. A local duel leaves personal records unchanged.

按 **1 → 3** 可在游戏里试验同一处木障。按住 **Tab** 看地图。双人轮流比赛时，先选一个世界，把选框移到目标关卡，按 **J** 再按回车。选关时按 **V** 看示范，按 **I** 显示操作。试试[六个分段练习](docs/DRILLS.md)。其他操作见 `docs/PLAY.txt`。

The game and graphics check require a desktop OpenGL driver. The maze demo and the simulation tests work without a game window. Verified on Windows x64 with JDK 17 and 21. The macOS and Linux launch paths have not been tested on those systems.

[Project and design notes](https://github.com/superboynick/perspicacous) · [Classroom download](https://github.com/superboynick/perspicacous/archive/refs/heads/classroom.zip)

The `lib` directory contains 56 third-party JARs. Their checksums and license texts are in `notices`.

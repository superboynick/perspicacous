# CUTLINE

Three first-person time trials. Eighteen courses. One more run.

![CUTLINE 的三套玩法](docs/images/worlds.jpg)

| 世界 | 你要做什么 | 第一关试一试 |
| --- | --- | --- |
| **1 · 终钟 / Last Bell** | 在山城里找齐青色封印，躲过追猎，冲进金色钟门。 | 抬头钩向封印。保留另一枚作为回程捷径。 |
| **2 · 雪盲 / Whiteout** | 穿过雪林击落无人机，边跑边夺械，从绿色救援门撤离。 | 只剩最后一发时，把整把武器掷向下一架无人机。 |
| **3 · 断层 / Breakline** | 在港口高架上连续过门，靠滑轨、跑墙和风口超过红色领航机。 | 跑上蓝轨，快到转弯时按空格跳离。 |

在主界面按数字选世界，再按 `1` 到 `6` 直接选关。推荐先试 **2 → 1**。起跑前可以转动镜头观察。做出第一个动作才开始计时。按 **R** 原地重开一局，按 **Esc** 暂停。每关的最快路线会成为下次挑战时的幽灵。

按住 **Tab** 查看地图。选关时按 **V** 看本关的 S 级示范，再按 **V** 从起点和示范幽灵竞速。按 **M** 再按回车，连续挑战同一世界的六关。重跑会计入全程时间，暂停和看菜单时停表。全程纪录和单关纪录分别保存。结算时按 **T** 回看本次尝试，选关时按 **T** 回看个人最佳。

## Run from source

Use JDK 17 or 21 and a desktop with an OpenGL driver. The Gradle wrapper downloads dependencies on the first build. On Windows, double-click [Play.cmd](Play.cmd) or use PowerShell.

```powershell
.\gradlew.bat run
.\gradlew.bat check
.\gradlew.bat verifyGraphics
```

On Linux or macOS use `./gradlew run`. For a Chinese windowed launch use `./gradlew run --args="--zh --windowed"`. The launcher also accepts `--en` and `--mute`. The game saves settings and individual course records in `~/.cutline`. No sign-in or server is involved.

## Controls

| Key | Action |
| --- | --- |
| WASD · mouse | Run and aim. Arrow keys can also steer. |
| Space · C or Ctrl | Jump and slide. Hold Space for edge jumps in Breakline. |
| Shift · Q | Dash and turn 180 degrees. |
| Left click or F | Fire. An empty Whiteout glove has a short-range pulse. |
| Right click or G | Tether in Last Bell. Throw your weapon in Whiteout. |
| E | Transform in Last Bell, retrieve a tool in Whiteout, recover at the last gate in Breakline. |
| Tab | Hold for the course map. The clock keeps running. |
| R · Esc | Retry or pause. |
| M | Start a six-course circuit from course select. Confirm with Enter. |
| V | Watch an S-rank route from course select. Press V again to race its ghost. |
| F1 · L · F11 · F3 | Controls, language, fullscreen and frame counter. |
| T | Review the latest attempt from the results, or the best recording from course select. |

在设置页按 **K** 可以改 18 项键位。选中动作后按新键，已被占用的键位会自动互换。左右 Shift、Ctrl 通用。鼠标左右键一直可用，菜单和回放保留单独的快捷键。

Press **K** in Settings to edit the keyboard layout. Select an action, then press the new key. Existing assignments swap. Esc cancels. Mouse buttons and menu shortcuts stay available.

## Race review

Circuit times include the time spent on retries and failed attempts. Pauses and menus stop the clock. Each world keeps its own circuit record alongside the six individual course records.

Each course comes with a demonstration recorded from a test pilot using normal game inputs. Review it at quarter speed, hold Tab to see the map or race it with **V**. Guide times and personal records are separate. In the two combat worlds, a split compares the number of objectives completed so you can try different routes.

Press **Space** to pause a recording. Use **A / D** to visit the previous or next split,
**left / right** to move one second, **up / down** to change speed and **.** to advance a single simulation tick.
Drag the timeline to review a turn. **H** hides the controls. **Esc** returns to the same menu.
The game records up to 15 minutes per attempt. Longer runs keep their times and route ghosts.

## Project notes

在 [Java 课堂导览](docs/CLASSROOM.md) 里，可以沿着一次破障动作读懂一帧游戏，动手验证迷宫最短路随障碍物的变化。

This CSA project was made with AI assistance. The course logic runs in Java independently of the desktop renderer. [Design and sources](docs/DESIGN.md), [movement measurements](docs/FEEL.md), [original artwork and generation notes](docs/ART.md), [soundtrack and audio tools](docs/AUDIO.md), [gameplay capture](docs/REEL.md).

`check` runs the headless simulation, timing, movement and save tests. `verifyGraphics` uses a hidden OpenGL window to run all the courses and render the menus. A graphics driver is required for that second command. The desktop game uses libGDX, LWJGL and FreeType. The bundled fonts carry their [OFL licenses](src/main/resources/fonts).

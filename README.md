# CUTLINE

Three first-person time trials. Eighteen courses. One more run.

![CUTLINE 的三套玩法](docs/images/worlds.jpg)

| 世界 | 你要做什么 | 第一关试一试 |
| --- | --- | --- |
| **1 · 终钟 / Last Bell** | 在山城里找齐青色封印，躲过追猎，冲进金色钟门。 | 抬头钩向封印。保留另一枚作为回程捷径。 |
| **2 · 雪盲 / Whiteout** | 穿过雪林击落无人机，边跑边夺械，从绿色救援门撤离。 | 只剩最后一发时，把整把武器掷向下一架无人机。 |
| **3 · 断层 / Breakline** | 在港口高架上连续过门，靠滑轨、跑墙和风口超过红色领航机。 | 跑上蓝轨，快到转弯时按空格跳离。 |

在主界面按数字选世界，再按 `1` 到 `6` 直接选关。推荐先试 **2 → 1**。起跑前可以转动镜头观察。做出第一个动作才开始计时。按 **R** 原地重开一局，按 **Esc** 暂停。每关的最快路线会成为下次挑战时的幽灵。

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
| F1 · L · F11 · F3 | Controls, language, fullscreen and frame counter. |
| T | Review the latest attempt from the results, or the best recording from course select. |

## Race review

Press **Space** to pause a recording. Use **A / D** to visit the previous or next split,
**left / right** to move one second, **up / down** to change speed and **.** to advance a single simulation tick.
Drag the timeline to review a turn. **H** hides the controls. **Esc** returns to the same menu.
The game records up to 15 minutes per attempt. Longer runs keep their times and route ghosts.

## Project notes

This CSA project was made with AI assistance. The course logic runs in Java independently of the desktop renderer. [Design and sources](docs/DESIGN.md), [original artwork and generation notes](docs/ART.md), [soundtrack and audio tools](docs/AUDIO.md).

`check` runs the headless simulation, timing, movement and save tests. `verifyGraphics` uses a hidden OpenGL window to run all the courses and render the menus. A graphics driver is required for that second command. The desktop game uses libGDX, LWJGL and FreeType. The bundled fonts carry their [OFL licenses](src/main/resources/fonts).

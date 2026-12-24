# CUTLINE

《终钟》是一款第一人称迷宫竞速游戏。新的单人试玩关「锁魂井」从高台空手开场。另有三个世界、18 张原版地图和迷宫工坊。

**[下载 Windows x64 免安装版](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip)**　·　[课堂源码包](https://github.com/superboynick/perspicacous/archive/refs/heads/classroom.zip)　·　[27 秒武器演示](https://github.com/superboynick/perspicacous/raw/refs/heads/media/Well-Arsenal.mp4)　·　[单局实机](https://github.com/superboynick/perspicacous/raw/refs/heads/media/The-Well.mp4)　·　[首关设计](docs/WELL.md)　·　[操作说明 / Controls](docs/PLAY.txt)

**断层双机竞速与锁魂井 1v1 单挑已开放。** 标题按 **N**。房主用方向键选赛道（最后一项是「THE WELL · 1v1」）、回车建房、按 **C** 复制邀请。另一台电脑按 **N → Ctrl+V → 回车**，双方再按回车准备。断层六关只需穿过终点门；锁魂井单挑每人 100 血，先拿 6 次击杀获胜，被击倒 2 秒后在各自出生点复活。[双机规则与自建中继 / Online race setup](tools/relay/README.md)

![锁魂井实机，左侧月刃、右侧手枪，正下方是第一名守卫](docs/images/well.png)

完整解压，双击 `CUTLINE.exe`，按 **回车**。直按 **W** 从高台踩下去，可以接到守卫手中那把枪。他开过一枪，你拿到的就是五发。站在起点朝守卫按右键，飞踢能赶在他开枪前夺到六发。也可以先往左拿刀，或往右拿枪。

| 手上 | 左键 / F | 右键 / G |
| --- | --- | --- |
| 徒手 | 出拳，冲上去能打出重拳 | 钩向守卫飞踢，或拉向青印和金环 |
| 月刃 | 挥砍 | 扔出飞刀，跑到落点捡回 |
| 手枪 | 开火，空枪近身砸击 | 投枪缴械 |

**破三枚青印，穿过铁闸冲进金色钟门。** 按住 **Tab** 看图，按 **R** 重来。标题页按 **1**，用 **Q / E** 切换六种打法，再按 **V** 看示范。想练出拳接刀，选「出拳夺刀」，在侧坡前按 **B** 接手。按 **Tab** 可从标题页进入原版关卡。

结算页右下角按数字或点击动作，可以从命中前 0.75 秒开始半速回看。回放中按 **B** 接手练习，**Esc** 退出。**T** 看整局。

Extract the entire Windows ZIP and launch `CUTLINE.exe`. The unsigned build includes Java. Press **Enter** for The Well, then run straight to stomp the first guard. A captured pistol keeps its remaining rounds. **LMB** punches, slashes or fires. **RMB** kicks or grapples while unarmed and throws your current weapon when armed. Break the three cyan seals and reach the gold bell. Press **Tab** on the title screen to access the original courses.

**Online.** Press **N** on the title screen. The host picks a track — the last option is **THE WELL · 1v1** — creates the room with Enter and copies the invite with **C**. The guest presses **N**, pastes with Ctrl+V and enters; both ready up with Enter. In the Well duel every player has 100 HP and respawns at their own spawn after two seconds. The first to six kills wins; Enter after the result starts a rematch. [Relay setup and rules](tools/relay/README.md)

**调鼠标**　在主菜单按 **O**，用左右键微调。新刻度 0 到 100 线性对应旧刻度 0 到 15，默认 100，等于旧版的 15。0 只关鼠标转向，方向键仍可用。按 **Q** 能立刻转身。

**Mouse**　Use **O** and the arrow keys. The new 0–100 scale covers the old 0–15. The default of 100 matches the old 15. Zero disables mouse look. Use **Q** to turn around.

[锁魂井与原版三世界的中英文按键卡 / Printable controls](docs/CUTLINE-Desk.pdf) · [看 35 秒双键开局 / First Moves](https://github.com/superboynick/perspicacous/raw/refs/heads/media/First-Moves.mp4) · [三种开局的图解与按键时机 / Step by step](docs/START.md)

[100 秒键盘首通 / Keys Only](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/Keys-Only.mp4) · [下载 11 条纯键盘路线 / Keyboard ghosts](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/CUTLINE-Keys.zip) · [4 张工坊隐藏路线 / Hidden routes](https://github.com/superboynick/perspicacous/tree/lessons/Workshop)

[自己画一关，进 3D 里试跑 / Maze Workshop](docs/WORKSHOP.md) · [看 40 秒工坊教学 / Watch](https://github.com/superboynick/perspicacous/raw/refs/heads/media/Workshop.mp4) · [课堂实验，拆掉一格墙能省几步？](docs/WORKSHOP-LAB.md)

![CUTLINE 的三套玩法](docs/images/worlds.jpg)

## 按 Tab 选择原版世界

[打开十八关实机图册，按物理步查找示范动作](docs/COURSES.md)

| [终钟 · Last Bell](docs/ROUTES.md) | [雪盲 · Whiteout](docs/WHITEOUT.md) | [断层 · Breakline](docs/BREAKLINE.md) |
| --- | --- | --- |
| [![在日蚀钟楼化魔，牵引到屋檐上方](docs/images/bell.jpg)](docs/images/bell.jpg) | [![在交错索道投掷武器夺械](docs/images/whiteout.jpg)](docs/images/whiteout.jpg) | [![在折潮堤右侧跑墙过海](docs/images/breakline.jpg)](docs/images/breakline.jpg) |
| Race through a maze. Transform and hunt the pursuers. | Chain throws and tree launches in the snow. | Run along walls and jump from high-speed rails. |
| [第六关原速示范 · 29.175 秒](https://github.com/superboynick/perspicacous/raw/refs/heads/media/Last-Bell.mp4) | [第六关原速示范 · 19.367 秒](https://github.com/superboynick/perspicacous/raw/refs/heads/media/Whiteout.mp4) | [第六关原速示范 · 32.058 秒](https://github.com/superboynick/perspicacous/raw/refs/heads/media/Breakline.mp4) |

想先对比三套玩法，可以解压[离线对比包](https://github.com/superboynick/perspicacous/archive/refs/heads/media.zip)，用浏览器打开 `index.html`。点「三路同看」让三关同步起跑。单看雪盲时，点「空中夺械」再用逗号和句号逐帧看换手。按 **L** 切换中英文。六部影片都在游戏里使用模拟输入录制。

| 世界 | 你要做什么 | 第一关试一试 |
| --- | --- | --- |
| **1 · 终钟 / Last Bell** | 在山城里找齐青色封印，躲过追猎，冲进金色钟门。 | 按住 `F + G`，沿钩索飞向正前方的青色封印，打碎再松手。 |
| **2 · 雪盲 / Whiteout** | 穿过雪林击落无人机，边跑边夺械，从绿色救援门撤离。 | 按住 `W + G`，看枪沿金线飞出去，跟着青线收回新武器。 |
| **3 · 断层 / Breakline** | 在港口高架上连续过门，靠滑轨、跑墙和风口超过红色领航机。 | 按住 `W + 空格`，看到 2/6 把空格换成 `D`，3/6 先松 D 再松 W。 |

在主界面按数字选世界，再按 `1` 到 `6` 直接选关。起跑前可以转动镜头观察，做出第一个动作才开始计时。按 **R** 原地重开一局，按 **Esc** 暂停。每关的最快路线会成为下次挑战时的幽灵。

按住 **Tab** 查看地图。选关时按 **V** 看本关的 S 级示范，再按 **V** 从起点和示范幽灵竞速。按 **M** 再按回车，连续挑战同一世界的六关。重跑会计入全程时间，暂停和看菜单时停表。全程纪录和单关纪录分别保存。结算时按 **T** 回看本次尝试，选关时按 **T** 回看个人最佳。

## 第一局就想跑到终点

**选 3 → 1，全程按住 W 和空格。** 从 1/6 开始，顶部过门数每增加一次就轻点 **E**，角色会回到刚通过的门并朝向下一段。5/6 是最后一次，保持前进，穿过黑白方格。下一局试试跳过第一次复位，看看能省多少时间。

**想把雪盲从 16.567 秒压到 8 秒内？** [下载键盘录像](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/CUTLINE-Keys.zip)，把 `2-1-easy.ctape` 拖进游戏主菜单，按 **I** 看五次投枪。再打开 `2-1-chain.ctape`，观察第二投之后的两个弯，玩家始终按着 W。按 **B** 可以接手，或按 **V** 从头竞速。[看四种节奏和单投练习](https://github.com/superboynick/perspicacous/blob/lessons/Keys/SNOW.md)。

[![纯键盘通关。左侧保留游戏完整视角，右侧显示实时路线，键盘亮起时可以跟做](docs/images/keys.jpg)](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/Keys-Only.mp4)

Choose **3 → 1** and hold **W + Space**. Tap **E** once as each gate registers, from 1/6 through 5/6. Keep going through the finish. The [keyboard guide](https://github.com/superboynick/perspicacous/tree/lessons/Keys) covers all three worlds with simulated controls.

## 跟着示范练一次

**刚跑完就能练丢时间最多的一段。** 结算地图上的金线就是这一段。下图的第 5 门比个人最佳慢 2.500 秒。按 **B** 或点击黄色按钮，直接从上一门接手，过第 5 门自动停表。按 **R** 再试，按 **Esc** 返回原结算画面。这里的练习不会增加连跑用时。若把重试改到了 B，结算页会提示用 V 练习。

![断层第一关结算。地图用金色画出第 4 门到第 5 门，左下方显示这一段慢了 2.500 秒](docs/images/training.jpg)

计时差取自这次实际挑战的对手。普通单关会对比起跑前的个人最佳，第一次通关会对比内置示范。若没有慢于对照的分段，就不显示练习按钮。练习结束时显示的是你相对刚跑完这一局的进步。

On the results screen, press **B** or click the gold bar to practice the leg where you lost the most time. The map marks it in gold. **R** restarts just that leg and **Esc** restores the result. Practice leaves your records and circuit clock untouched.

**先看雪盲第一关的三次动作。** 回放时按 **I** 查看操作轨迹。按 **End** 暂停在终点，再按 **R** 回到开局。连按三次 `]` 就能看到第 1 步开火加冲刺、第 25 步投枪、第 46 步磁吸。按 `[` 回到上一个动作，逗号、句号逐步后退和前进。试试[六个可以跑赢示范的小练习](docs/DRILLS.md)。

[![第 25 步投出武器，左上显示连续输入](docs/images/inputs.jpg)](docs/DRILLS.md)

**想练一个难点，可以从录像接手。** 播放任意示范、对手或个人录像，用 **A / D** 跳到分段，再用左右键微调。按 **B** 保留原来的速度、朝向、装备和敌人位置，移动或使用能力才继续。按 **R** 回到同一个练习点，按 **Esc** 回到暂停的录像。录像已经结束时，按 **B** 可以重练最后 3 秒。练习不会写入单关或连跑纪录。

**在哪一段丢了时间？** 回放时按住 **Tab**，移动鼠标或用上下键选一段，地图会亮起对应路线。点击或按回车定位，松开 **Tab** 后按 **B** 单独练习。达到这段的目标就会停表，显示你比原录像快慢多少。按 **R** 重试。想一路练到终点，可以直接在时间轴定位再按 **B**。下图中，第 2 门比示范多花了 1.642 秒，到这里累计落后 2.100 秒。

![断层第一关分段表高亮第 2 门，左侧地图同步显示相应路段](docs/images/splits.jpg)

## 追逐幽灵路线

**想先挑个对手？** [下载 24 个 S 级幽灵，约 103 KB](https://github.com/superboynick/perspicacous/raw/refs/heads/rivals/CUTLINE-Ghosts.zip)。解压后将 `2-3.ctape` 拖进主菜单，按 **V** 跟跑。文件名末尾有 `-keys` 的六条断层路线全程只用 W、空格、Shift 和左右方向键。这组自动输入与游戏内置示范各自独立。

**想练一枪击落两架无人机？** 解压[离线练习包](https://github.com/superboynick/perspicacous/archive/refs/heads/rivals.zip)，用 Chrome 或 Edge 打开 `index.html`。选「雪盲 → 03 → 慢看动作」，再点「4–5」和「循环本段」。电弧命中时，地图上会同时亮起两条线。按 `[` 和 `]` 找前后两次按下，按逗号或句号逐步看。点「保存幽灵」即可拿到同一条路线的游戏录像。

[![雪盲第三关同步显示第一人称画面、俯视图、键盘和速度，一发电弧击落两架无人机](docs/images/rivals.jpg)](https://github.com/superboynick/perspicacous/tree/rivals)

Open the [offline viewer](https://github.com/superboynick/perspicacous/archive/refs/heads/rivals.zip) and press **L** for English. Each of the 24 simulated runs pairs real gameplay with a map, key presses, speed and a drill. [Rebuild the ghosts from the input tables in Java](https://github.com/superboynick/perspicacous/blob/rivals/REPRODUCE.md) or just [download the small pack](https://github.com/superboynick/perspicacous/raw/refs/heads/rivals/CUTLINE-Ghosts.zip) to race them.

导出自己的路线，可以在另一台电脑上回放或跟跑。

![三种赛道的幽灵跑者，动作随路线记录变化](docs/images/ghosts.jpg)

1. 通关后按 **T** 回放，按 **X** 导出挑战，再按 **O** 打开文件夹。选关页也能用 **T** 打开个人最佳。
2. 把生成的 `.ctape` 文件交给同学。对方可以在主界面或选关页把它拖进游戏窗口。全屏时可先按 **F11**。
3. 先看对方怎么跑，再按 **V** 和对手竞速。每次刷新分段，左上角会显示时间差。按 **R** 可以反复挑战同一个人。

按 **X** 导出的挑战放在 `~/.cutline/races`，个人最佳录像放在 `~/.cutline/replays`。录像仅包含游戏输入、计时和路线校验信息。游戏不会自行上传文件。打开录像时会在本机重演整局，核对分段和终点。这个检查能发现损坏或不兼容的路线，无法证明是谁操作的。导入不改个人纪录。

## 迷宫工坊 / Maze Workshop

解压 Windows 版后，双击 **Workshop.exe**。在第一张图按 **Tab** 比较步行和破障，按 **Enter** 跳进自己画的地图。按 **I** 看自动试跑的按键和第一人称画面，再按 **B** 从当前速度和位置接手。按 **J** 可以直接选三张手工挑战。

[![三封挑战书，钥匙孔、岔路和天际线](docs/images/workshop-challenges.jpg)](docs/WORKSHOP.md)

**先试钥匙孔**　按 **J → 1 → 回车** 载入地图。再按一次回车，等计时器出现，保持朝向，按住 **Shift 和 F**。第一枪破门，第二枪可以穿过钟门打碎后面的封印。成功后按 **X** 导出 `.mazerun`，同学把这一个文件拖进工坊就能拿到地图和你的幽灵。

[看 60 秒课堂短片《走不通？》](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/No-Footpath.mp4) · [工坊操作与分享](docs/WORKSHOP.md) · [八条带按键的路线](workshop/src/main/resources/challenges/Routes.md) · [最短路线课堂实验](docs/WORKSHOP-LAB.md)

Launch **Workshop.exe** to draw, test and share your own maze. **J** opens three expert challenges. **I** shows a route, its first-person view and the actual controls. **B** lets you take over for practice. Drop a `.mazerun` file from the included `Challenges` folder onto the editor and press **G** after confirming to race its ghost.

## 离线 Java 课堂包 / Editable Java lab

学校电脑有 JDK 17 或 21 的话，先下载并解压 **[离线 Java 课堂包](https://github.com/superboynick/perspicacous/archive/refs/heads/classroom.zip)**。包内包含源码和编译要用的库。在解压目录打开终端，用下表中的 Lab 脚本启动。`CUTLINE.exe` 仅随 Windows 免安装版提供。可以跟着[课堂导览](docs/CLASSROOM.md)改一行 Java，观察迷宫里的捷径是否还存在。

| 想试什么 | Windows | macOS / Linux |
| --- | --- | --- |
| 并排看破障前后的最短路 | `.\Lab.cmd maze` | `sh lab.sh maze` |
| 测量四条路线和两组射击时机 | `.\Lab.cmd paths` | `sh lab.sh paths` |
| 从源码启动迷宫工坊 | `.\Lab.cmd workshop` | `sh lab.sh workshop` |
| 编译并检查 19 关的逻辑 | `.\Lab.cmd test` | `sh lab.sh test` |
| 从改过的源码启动游戏 | `.\Lab.cmd` | `sh lab.sh` |

课堂包的草稿和成绩单独存在解压目录的 `classroom-data` 里。可以随意改物理参数做实验，保留正式版的个人最佳。

The [offline lab](https://github.com/superboynick/perspicacous/archive/refs/heads/classroom.zip) compiles the source with your JDK. Run the commands above inside the extracted lab folder. The lab keeps its own saves in `classroom-data`. Tested on Windows x64 with JDK 17 and 21. The macOS and Linux launch commands have not been tested on those systems.

## Run from source

Use JDK 17 or 21 and a desktop with an OpenGL driver. The Gradle wrapper downloads dependencies on the first build. On Windows, double-click [Play.cmd](Play.cmd) or use PowerShell.

```powershell
.\gradlew.bat run
.\gradlew.bat check
.\gradlew.bat verifyGraphics
.\gradlew.bat verifyEndurance -PenduranceWell
.\gradlew.bat workshop
.\gradlew.bat checkWorkshop verifyWorkshop
.\gradlew.bat classroomZip
```

On Linux or macOS use `./gradlew run`. For a Chinese windowed launch use `./gradlew run --args="--zh --windowed"`. The launcher also accepts `--en` and `--mute`. The game saves settings and individual course records in `~/.cutline`. No sign-in or server is involved.

## Controls

| Key | Action |
| --- | --- |
| WASD · mouse | Run and aim. Arrow keys can also steer. |
| Space · C or Ctrl | Jump and slide. Hold Space for edge jumps in Breakline. |
| Shift · Q | Dash and turn 180 degrees. |
| Left click or F | Punch, cut or fire in The Well. An empty Whiteout glove has a short-range pulse. |
| Right click or G | Kick, grapple or throw in The Well. Tether in Last Bell. Throw your weapon in Whiteout. |
| E | Transform in The Well or Last Bell, retrieve a tool in Whiteout, recover at the last gate in Breakline. |
| Tab | Hold for the course map. The clock keeps running. |
| R · Esc | Retry or pause. |
| M | In an original world, start a six-course circuit from course select. Confirm with Enter. |
| V | Watch an S-rank route from course select. Press V again to race its ghost. |
| F1 · L · F11 · F3 | Controls, language, fullscreen and frame counter. |
| T | Review the latest attempt from the results, or the best recording from course select. |
| I | Show the input timeline during a replay. Press `[` and `]` to move between actions. |
| B | Take over from a replay. Retry the same moment with R. Escape returns to the paused recording. |
| X · O | When reviewing your own clear, press X to export, then O to open the folder. |

在设置页按 **K** 可以改 18 项键位。选中动作后按新键，已被占用的键位会自动互换。左右 Shift、Ctrl 通用。鼠标左右键一直可用，菜单和回放保留单独的快捷键。

Press **K** in Settings to edit the keyboard layout. Select an action, then press the new key. Existing assignments swap. Esc cancels. Mouse buttons and menu shortcuts stay available.

## Race review

![雪盲第五关的 S 级示范，可以逐段查看后按 V 挑战](docs/images/review.jpg)

Circuit times include the time spent on retries and failed attempts. Pauses and menus stop the clock. Each original world keeps its own circuit record alongside the six individual course records.

Each course comes with a demonstration recorded from a test pilot using normal game inputs. Review it at quarter speed, hold Tab to see the map or race it with **V**. Guide times and personal records are separate. In the two combat worlds, a split compares the number of objectives completed so you can try different routes.

Press **Space** to pause a recording. Use **A / D** to visit the previous or next split,
**left / right** to move one second, **up / down** to change speed and **comma / period** to step backward or forward one simulation tick.
Drag the timeline to review a turn. **H** hides the controls. **Esc** returns to the same menu.
The game records up to 15 minutes per attempt. Longer runs keep their times and route ghosts.

Hold **Tab** in a replay to compare your route with the opponent you raced. The leg column measures time gained or lost since the last split. The total column compares elapsed times from the start. Negative means faster. Simultaneous hits share one row. Hover to see the path, then click to pause at the start of that leg. Your saved best is compared with the S route. If you watch a guide without having a personal best, the table shows the guide's times alone.

With **Tab** held, **up / down** also selects a split. Click or press **Enter** to go to its start. Release **Tab** and press **B** for a timed attempt. The clock stops at the selected target count or exit and shows your difference from the recording. Hit **R** to run it again. A failed final leg lets you play through the loss.

For free practice, pick a point on the timeline and press **B**. Look around before acting. The simulation resumes with the recorded velocity, equipment, cooldowns and opponent positions. In the last quarter second, **B** starts three seconds before the end, or at the beginning of a shorter tape. Practice never changes records or circuit time.

To race a friend on another computer, send them the exported `.ctape`. Drop a single file on the home or course screen and press **V** to race. The game checks a full playback before it offers the challenge. Imported routes stay separate from personal records. Files never leave your computer unless you share them.

## Project notes

在 [Java 课堂导览](docs/CLASSROOM.md) 里，可以沿着一次破障动作读懂一帧游戏，动手验证迷宫最短路随障碍物的变化。

[单人计时和操作测试](docs/VERIFICATION.md)记录了如何在独立存档中验证鼠标、重跑和录像。

This CSA project was made with AI assistance. The course logic runs in Java independently of the desktop renderer. [Design and sources](docs/DESIGN.md), [movement measurements](docs/FEEL.md), [original artwork and generation notes](docs/ART.md), [soundtrack and audio tools](docs/AUDIO.md), [gameplay capture](docs/REEL.md).

[逐帧验证六条路线 / Check every takeover in The Well](tools/qa/README.md)

`check` runs the headless simulation, timing, movement and save tests. `verifyGraphics` uses a hidden OpenGL window to run all the courses and render the menus. `verifyEndurance -PenduranceWell` runs all six Well routes, replays, practice takeovers and retries in a silent, hidden window. Both rendering checks need a graphics driver. Add `"-PenduranceCsv=build/well.csv"` to the endurance command to save the measurements. Choose a new filename for each run. The desktop game uses libGDX, LWJGL and FreeType. The bundled fonts carry their [OFL licenses](src/main/resources/fonts).

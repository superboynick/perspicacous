# 迷宫工坊 · Maze Workshop

用鼠标画一张俯视图，按 **Enter** 跳进图里跑一趟。按 **Backspace** 回来挪一块木障，再试一次。六个槽位沿用终钟的山城、追猎者和化魔规则。自制图的计时与主游戏十八关分开保存。

[看 40 秒工坊教学 / Watch the tour](https://github.com/superboynick/perspicacous/raw/refs/heads/media/Workshop.mp4) · [跟着第一张图做一次 Java 实验](WORKSHOP-LAB.md) · [终钟的射击、钩索与化魔](ROUTES.md) · [返回游戏主页](../README.md)

![双院回廊的俯视图，出生预览指向青色封印](images/workshop.jpg)

## 第一次试跑

1. 解压 [Windows 便携版](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip)，双击 `Workshop.exe`。也可从源码运行 `.\gradlew.bat workshop`。按 **1** 选双院回廊。已有作品可先按 **X** 导出，再按 **Home** 恢复这张初始图。
2. 绿色三角是你的位置。按 **Tab** 切到金色路线，观察中间那块木障。绕行 26 格，破障后只要 16 格，相差 40 米。
3. 按 **V** 看一遍自动试跑，再按 **G** 从起点追示范。等计时器出现，保持向北，按住 **F + G**，也可以同时按住鼠标左右键。飞向第一枚封印，击破后向右转，穿过中央木障，拿到第二枚封印，再向左转冲进金色钟门。
4. 按 **R** 重来，按 **Backspace** 回工坊。选高墙，点一下木障所在的 `(9,8)`。现在两条路线都要走 26 格。按 **Z** 撤销整笔。

![双键开局第 23 步的第一人称画面，计时器显示 0.192 秒](images/workshop-seal.jpg)

按键以默认设置为例。工坊启动时读取主程序保存的画质、灵敏度和键位。游戏中的射击、钩索、移动和重试会跟随改键。**F1** 随时看帮助，**L** 切换语言，**F11** 切换全屏，编辑时按 **M** 切换静音。

## 三封挑战书

![挑战书的三张手绘矢量海报，白色部分显示真实地图路径](images/workshop-challenges.jpg)

编辑时按 **J** 看挑战书。数字选图后按回车载入，再按回车试跑。三个挑战有四个目标，岔路的两种顺序分别计数。只有在完整的原图上亲自从起点通关才会获得标记。按 **J** 可以看进度。记录保存在 `.cutline/workshop/challenges`，六个槽位通用。

开跑前先看准星下方的蓝条。钥匙孔只按冲刺和射击，按了前进或钩索会失去标记。岔路完成一种顺序后，蓝条会提醒你下一局先拿哪边。天际线的高手路线沿中线钩过高台，偏离主通道后再看步行提示。

| 地图 | 目标 | 可以先试的动作 | 自动示范 | 高手路线 |
| --- | --- | --- | ---: | ---: |
| 钥匙孔 | 只用冲刺和射击。这两项都要用到 | 保持朝向，按住 Shift 和 F | 0.550 秒 | 0.217 秒 |
| 岔路 | 左边和右边各做一次首枚封印，均跑赢自动示范 | 起跑前转向一侧，钩到一枚就 Q 掉头 | 4.808 秒 | 2.892 秒 |
| 天际线 | 不开枪，撞倒两名守卫 | W 前进，连续钩两枚高环，落地后再钩封印 | 10.650 秒 | 3.683 秒 |

表中数据由模拟输入完成。想跑另一种顺序，可以把 Windows 包里 `Challenges/02-Intact.mazerun` 拖到工坊。它会先拿左边的封印，把三扇木门都留在原处，用时 4.517 秒。[看八条路线的按键时间表](../workshop/src/main/resources/challenges/Routes.md)，或[只看各关提示](../workshop/src/main/resources/challenges/README.md)。

## 四条隐藏路线

[《走不通？》60 秒课堂短片](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/No-Footpath.mp4) · [双语分镜和录制源码](https://github.com/superboynick/perspicacous/tree/lessons/NoFootpath)

**步行搜索能找到七枚封印中的六枚。** 在第 34.5 秒看 `3-321` 怎么从屋檐上飞过。到第 39.33 秒暂停，视点距离院内封印还有 10.69 米，下一步缩短到 10.50 米，这时开火就能击中。第 45 秒开始，黄色圆圈标出四张图上共 14 个可以单独擦除的墙格。按工坊底栏的坐标，左上角是 `(0,0)`。试着在 `3-321` 只擦掉 `(9,15)` 的墙，按 **Tab** 比较步行和允许破障时各要走几格。

**步行地图上标红的封印能不能拿到？** [下载四张迷宫](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/CUTLINE-Four-Routes.zip)，解压后把 `5-373.mazerun` 拖进工坊，核对槽位再按 **Enter**。文件包含地图和无伤录像。按 **Enter** 自己试，**V** 看完整示范，或 **G** 从头竞速。已有手绘地图时，可先按 **X** 导出备份。

要单独练第二枚封印，按 **I** 复盘，按两次 **D**，再按英文逗号退一步。第 136 步按 **B** 接手，稍向右转，瞄准跳板对面的青色封印，按 **F** 开火。按 **R** 重试，**Backspace** 回到复盘。

![飞檐关第七枚封印所在的封闭小院，从屋脊上方可以看见目标](images/workshop-roof.jpg)

**图中为 3-321「飞檐」。** 玩家先利用金环提高落点，再俯射墙内目标。想自己练这一钩，在复盘里依次按 **End、A、←、←、]**，再按英文逗号，停在第 1,988 步。**B** 接手后点 **G**。同一张图也可以只擦掉一格墙，让自动试跑找到步行路线。

[看四个练习点](https://github.com/superboynick/perspicacous/blob/lessons/Workshop/PLAY.md) · [课堂解法与 14 种单格改动](https://github.com/superboynick/perspicacous/blob/lessons/Workshop/LAB.md) · [复验 Java 程序](https://github.com/superboynick/perspicacous/tree/lessons/Workshop)

## 复盘和接手

**跟着影片找第四钩。** 在编辑器按 **J → 3 → Enter** 载入「天际线」。按 **I**，确认左侧选中高手路线，如果需要可按 **2** 切换。按四次 `]`，再按一次逗号，就停在第 252 步。按 **B** 接手，等左上角出现 2.100 秒，按住 **W + G** 飞向最后一枚封印。能量满了就按 **E + Shift** 化魔冲刺。

[![第二次出钩时的实机画面。右侧折线依次标出四钩和高度，底部显示按键](images/tour.jpg)](https://github.com/superboynick/perspicacous/raw/refs/heads/media/Workshop.mp4)

影片右侧的曲线来自 120 Hz 物理模拟。打开[离线放映室](https://github.com/superboynick/perspicacous/archive/refs/heads/media.zip)里的「迷宫工坊」，点「B 接手」直达第 27.6 秒。[录制方法和按帧时间表](../tools/demos/WorkshopTour.md)里列出了整条路线。

在编辑页或播放全屏示范时按 **I**。左侧亮起的是物理模拟收到的动作，键名按这台电脑的设置显示。中间是当前角色、追猎者和路线，右上角是同一时刻的 3D 场景。底部金色短线标记新动作，绿色菱形标记拿到封印。

![第一枚封印在第 23 步击破，角色速度每秒 34 米，左侧同时亮起 F 和 G](images/workshop-review.jpg)

| 按键或鼠标 | 作用 |
| --- | --- |
| `1`、`2`、`3`、`4` | 在自动示范、高手、导入的对手和最近一条本机录像之间切换。灰色表示暂时没有这条路线 |
| 空格、上下键 | 播放或暂停，速度可选 0.25、0.5、1 和 2 倍 |
| 拖时间轴或点击地图 | 定位到这一步，或最靠近鼠标的路线位置 |
| `[`、`]` 或 `A`、`D` | 跳动作或跳封印 |
| 逗号、句号或左右键 | 前后一个物理步或一秒。每秒 120 步 |
| `Home`、`End` | 跳到起点或终点 |
| `B` | 练习后半程。先观察，行动才继续。R 重练，退格返回复盘 |
| `G` | 回起点挑战这条幽灵。完整通关可以写入成绩 |
| `Esc` | 返回编辑器 |

按 **V** 看原速示范时，右上角显示录像来源、第几个物理步和对应的操作键。亮底表示这一步正在使用的操作，暗底彩字表示刚刚松开，最多保留约 0.1 秒。菜单和回放的快捷键固定，跑动时显示的是你的键位。

![天际线高手示范，第 324 步刚刚化魔，继续前进和冲刺](images/workshop-demo.jpg)

按 **I** 复盘。在天际线的高手录像中，从开头依次点五次 `]`，停在第 321 步。此时转化和冲刺同时触发，正好进入守卫通道。按逗号退一步再按 **B**，就能自己练化魔和冲刺。接手会恢复当时的速度、冷却、木障和敌人。如果在终点接手，会自动回到最后三秒，短录像从第零步开始练。练习不会写入个人纪录，也不会解锁目标。

![天际线第 321 步，W、Shift 和 E 同时生效](images/workshop-skyline.jpg)

## 自己画图

| 操作 | 效果 |
| --- | --- |
| `1` 到 `6` | 选布局，分别保存。上方按钮也能点 |
| 左键拖动、右键拖动、中键 | 绘制、擦成地面、取样 |
| `[` 和 `]` | 前后换工具。起点和钟门工具只移动一个标记，沿途的格子保留原样 |
| `Z` 和 `Y` | 撤销和重做。连续一笔只占一次，最多保留 64 笔 |
| `N`、`B`、`Home` | 生成下一张、载入对应正式关的副本、恢复初始图。都可以撤销 |
| `T` 或点右上角 | 旋转出生预览，每次 90 度。试跑起点始终面朝北 |
| `Tab` | 轮换步行路线、破障路线和隐藏 |
| `Enter`、`V`、`G` | 自己试跑、观看当前路线、挑战该幽灵。自跑时可显示这张图的个人最佳幽灵 |
| `J`、`I` | 选择挑战书、打开当前路线的复盘 |
| `Esc` | 暂停。再按一次返回编辑器 |
| `X`、`O` | 导出文本、打开导出目录 |

**步行数字怎么算？** 每格 4 米。按上下左右四个方向，经过全部封印格再到钟门。[寻路代码](../workshop/src/main/java/bell/workshop/RoutePlan.java) 用广度优先搜索算格子距离，再比较拿封印的顺序。步行只走平地，避开矮墙、高台、低顶和跳板。破障路线还允许走木障格。两者都忽略战斗耗时。红底目标在当前规则下无法步行到达。

**为什么有时看不到示范？** [自动试跑](../workshop/src/main/java/bell/workshop/AutoRoute.java) 会在后台按实际物理试走，最多花 500 毫秒，每条候选路线最多模拟 120 秒。只有真正过关的输入才会用来演示。自动试跑可能输给追猎者，也可能错过玩家能走的立体捷径。这时照样可以按 **Enter** 尝试。

## 交换地图

把一张 UTF-8 编码的 `.txt` 或 `.maze` 文件拖进编辑页，按回车确认导入。源文件保持原样。也可以把文件拖到 `Workshop.exe` 上。导入会替换当前布局，按 **Z** 可以恢复上一张。右下角显示槽位的保存状态。底栏列号、行号从左上角 `(0,0)` 开始，右为正列，下为正行。

文件最大 4 KiB，每边 7 至 41 格，各行等宽，外圈全用 `#`。只接受普通本地文件。起点和钟门各一个，至少一个封印，最多八个。敌人合计最多十六名。

| 字符 | 放置的物件 |
| --- | --- |
| `#`、`.`、`@`、`E`、`S` | 高墙、地面、起点、钟门、封印 |
| `H`、`W` | 追猎者、守望者 |
| `%`、`g`、`+`、`^` | 木障、钩环、能量、跳板，每种最多 32 个 |
| `v`、`c`、`=` | 矮墙、低顶、高台，每种最多 128 个 |

**存档位置**　在用户目录下的 `.cutline/workshop`。每次松开画笔保存一次。地图存为 `slot-1.txt` 到 `slot-6.txt`。导出文件在 `exports`，每次都使用新文件名。工坊按槽位和地图全文区分成绩，修改一格后另计，撤销到原图可找回原来的纪录。同学想在一致的环境里比成绩，请用同一个槽位导入同一份文件。

如果另一个窗口改写了同一份地图，或磁盘无法写入，工坊会显示警告并保留当前窗口的编辑结果。按 **X** 导出副本，确认文件存在后再退出。撤销历史只保留到本次关闭窗口。

**换了整张地图，重新打开后想找回旧稿。** 例如第 5 槽的手绘图被换成了挑战图。按 **5** 回到该槽，按 **O** 打开 `exports`，找 `Backup-slot-5-` 或 `CUTLINE-slot-5-` 开头的文本，拖进编辑器，按回车确认。若有多个旧稿，可按修改时间或文件内容区分。刚换图还没有退出时，直接按 **Z** 即可。

工坊在更换整张手绘图之前检查副本。生成新图、恢复初始图、载入正式关、导入文本或挑战、跨整张地图撤销和重做时都会检查。同一槽位已有内容完全匹配的副本就复用。旧副本若被移动或修改，会另存一份。保存失败时保留原图。手动按 **X** 导出仍然每次新建文件。

初始图、内置挑战、对应正式关和本次打开工坊后生成且没有改动的随机图通常可以重建，工坊会跳过额外副本。重开后无法辨别来源的地图按手稿保护。单笔涂改走普通撤销流程，若要保留某一步，请在继续编辑前按 **X**。

若成绩目录临时无法写入，最佳成绩会标为「仅在内存」。改图后这条成绩仍属于原来的布局。重新打开原图、再次通关或退出前，工坊会尝试补写。若退出时仍有未保存的成绩，工坊会列出涉及的槽位。此时可以取消退出，恢复目录写入权限后再试。

## 把你的时间发给同学

- 只想分享地图，在编辑页按 **X**。想把跑法也带上，在过关结算页或复盘页按 **X**，再按 **O** 打开文件夹。游戏只在本机写文件。复盘时导出的是左边选中的录像。
- 文件名中 `Local` 表示本局，`Rival` 是导入的对手，`Guide` 是自动示范，`Expert` 是高手路线。`CUTLINE-1-Local-26t-…` 表示槽位 1 本机完成的 26 步录像。按键可以不同，即使时间一样。发给同学之前看一下文件名。
- 同学把一个 `.mazerun` 文件拖进编辑器。工坊会在后台从零重演这局，验证通过才显示目标槽位和时间。确认前可按 **Esc** 取消。按 **G** 就能和对手一起起跑。
- 地图和成绩会自动保存。复盘中的对手和本局录像在内存里，各槽保留最近一份，关程序前可以用 **X** 导出。没有重演输入的旧成绩仍可作为个人幽灵使用。
- 工坊录像最多 180 秒，最长 390,538 字节。一次显示间隔若超过 250 毫秒，运行中来不及模拟的时间仍会记入成绩。跳过时间、未通关或超过长度限制的尝试无法导出。这些规则只管工坊，主游戏继续用 `.ctape`。

[MapReplay.java](../workshop/src/main/java/bell/workshop/MapReplay.java) 记录槽位、地图文本和 120 Hz 的视角、移动与动作。它不保存玩家姓名，导入时也不读取对方声称的成绩。重演能够检验输入是否通关，无法证明操作来自哪位玩家。

## From the keyboard

Launch `Workshop.exe` or run `./gradlew workshop`. Press **L** for English. Paint with the left mouse button, erase with the right, pick a tool with the middle. **Tab** compares walking routes before and after breaking planks. **Enter** takes you inside. **V** shows the selected route. **G** races it. Use **Backspace** to edit again. Scores belong to one layout in one slot.

**J** opens three expert challenges. **I** opens a synchronized replay. Choose **1** for the guide, **2** for the expert, **3** for an imported ghost or **4** for your latest clear. Space plays. Use brackets for actions, comma and period for single steps, and **B** to take over. Practice leaves records and goals untouched. **X** exports the current map in the editor or the map and inputs together in a replay or on the results screen. Drop one file onto the editor to import it. Export a run before closing if you want to keep the actual inputs. The workshop shares complete runs up to three minutes with no skipped time.

## 构建和验证

在项目根目录使用 JDK 17 或 21。首次运行 Gradle 需要下载依赖。字体子集已随源码提供，构建无需安装 Python。

```powershell
.\gradlew.bat workshopJar checkWorkshop verifyWorkshop
```

`checkWorkshop` 验证格子规则、文件、寻路和自动玩家。`verifyWorkshop` 在隐藏窗口里从编辑到通关，使用临时存档和进程内部的模拟按键，输出截图到 `build/workshop-report`。需要 OpenGL。工坊单独编译到 `build/libs/workshop-1.0.0.jar`，与主游戏共用 3D 渲染器和运动逻辑。

在 Windows x64 上用 JDK 21 运行 `.\tools\Package-Windows.ps1` 可以生成带两个启动器和八条挑战录像的便携 ZIP。已有依赖缓存时可以加 `-Offline`，只打包主游戏时加 `-CampaignOnly`。脚本先构建、运行验证，再解压到新目录，比较每个文件并运行两个启动器的 `--check`。

给单启动器游戏加上工坊时，请用**同一次源码版本**构建游戏和工坊，两者共用界面和输入接口。将下方的输入路径换成单启动器目录。输出目录需要是新路径。这条命令只加启动器、启动配置和工坊 JAR。方便单独拖入的录像和地图可以从[挑战文件夹](../workshop/src/main/resources/challenges)复制。

```powershell
.\workshop\Add-Workshop.ps1 -Player .\CampaignOnly\CUTLINE -Jar .\build\libs\workshop-1.0.0.jar -Output .\build\WithWorkshop
```

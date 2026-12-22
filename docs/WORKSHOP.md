# 迷宫工坊 · Maze Workshop

用鼠标画一张俯视图，按 **Enter** 跳进图里跑一趟。按 **Backspace** 回来挪一块木障，再试一次。六个槽位沿用终钟的山城、追猎者和化魔规则。自制图的计时与主游戏十八关分开保存。

[跟着第一张图做一次 Java 实验](WORKSHOP-LAB.md) · [终钟的射击、钩索与化魔](ROUTES.md) · [返回游戏主页](../README.md)

![双院回廊的俯视图，出生预览指向青色封印](images/workshop.jpg)

## 第一次试跑

1. 从源码运行 `.\gradlew.bat workshop`，或在含工坊的 Windows 便携版中双击 `Workshop.exe`。按 **1** 选双院回廊。已有作品可先按 **X** 导出，再按 **Home** 恢复这张初始图。
2. 绿色三角是你的位置。按 **Tab** 切到金色路线，观察中间那块木障。绕行 26 格，破障后只要 16 格，相差 40 米。
3. 按 **V** 看一遍自动试跑，再按 **G** 从起点追示范。等计时器出现，保持向北，按住 **F + G**，也可以同时按住鼠标左右键。飞向第一枚封印，击破后向右转，穿过中央木障，拿到第二枚封印，再向左转冲进金色钟门。
4. 按 **R** 重来，按 **Backspace** 回工坊。选高墙，点一下木障所在的 `(9,8)`。现在两条路线都要走 26 格。按 **Z** 撤销整笔。

![双键开局第 23 步的第一人称画面，计时器显示 0.192 秒](images/workshop-seal.jpg)

按键以默认设置为例。工坊启动时读取主程序保存的画质、灵敏度和键位。游戏中的射击、钩索、移动和重试会跟随改键。**F1** 随时看帮助，**L** 切换语言，**F11** 切换全屏，编辑时按 **M** 切换静音。

## 自己画图

| 操作 | 效果 |
| --- | --- |
| `1` 到 `6` | 选布局，分别保存。上方按钮也能点 |
| 左键拖动、右键拖动、中键 | 绘制、擦成地面、取样 |
| `[` 和 `]` | 前后换工具。用起点或钟门工具移动唯一标记 |
| `Z` 和 `Y` | 撤销和重做。连续一笔只占一次，最多保留 64 笔 |
| `N`、`B`、`Home` | 生成下一张、载入对应正式关的副本、恢复初始图。都可以撤销 |
| `T` 或点右上角 | 旋转出生预览，每次 90 度。试跑起点始终面朝北 |
| `Tab` | 轮换步行路线、破障路线和隐藏 |
| `Enter`、`V`、`G` | 自己试跑、观看示范、挑战示范。自跑时显示这张图的个人最佳幽灵 |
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

## From the keyboard

Launch `Workshop.exe` or run `./gradlew workshop`. Press **L** for English. Paint with the left mouse button, erase with the right, pick a tool with the middle. **Tab** compares walking routes before and after breaking planks. **Enter** takes you inside. **V** shows a successful simulation when available. **G** races it. Use **Backspace** to edit again, **X** to export, or drop one text map onto the editor and confirm. Scores belong to one layout in one slot.

## 构建和验证

在项目根目录使用 JDK 17 或 21。首次运行 Gradle 需要下载依赖。字体子集已随源码提供，构建无需安装 Python。

```powershell
.\gradlew.bat workshopJar checkWorkshop verifyWorkshop
```

`checkWorkshop` 验证格子规则、文件、寻路和自动玩家。`verifyWorkshop` 在隐藏窗口里从编辑到通关，使用临时存档和进程内部的模拟按键，输出截图到 `build/workshop-report`。需要 OpenGL。工坊单独编译到 `build/libs/workshop-1.0.0.jar`，与主游戏共用 3D 渲染器和运动逻辑。

在 Windows x64 上，若已有完整的单启动器游戏目录，可用 JDK 21 为它生成带工坊的副本。输出目录需要是新路径。脚本会逐文件核对原件，并运行两个启动器的 `--check`。

```powershell
.\workshop\Add-Workshop.ps1 -Player .\release\CUTLINE -Jar .\build\libs\workshop-1.0.0.jar -Output .\build\WithWorkshop
```

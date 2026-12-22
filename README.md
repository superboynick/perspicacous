# CUTLINE · 双人竞速、键盘首通与隐藏路线

[下载 Windows 游戏](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip)　·　[回到课程源码](https://github.com/superboynick/perspicacous)　·　[看三套实机画面](https://github.com/superboynick/perspicacous/raw/refs/heads/media/CUTLINE.mp4)

## 同屏竞速 / VERSUS

[![同一台电脑，两个第一人称视角](Gallery/versus.jpg)](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/Versus.mp4)

**[60 秒双人实机 / Watch](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/Versus.mp4)** · [中文字幕](Versus.zh.srt) · [English captions](Versus.en.srt) · [逐关练习单](Versus/Practice.zh-CN.md) · [Practice cards](Versus/Practice.en.md) · [Java 实机录制与时间表](Versus/README.md)

打开 `Versus.exe`，按 **3 和回车**。倒计时出现，P1 按住 **W + 空格**，P2 按住 **I + 逗号**，每次过门后各点一次 **E / O**。在选关页按 **2 → F6** 看两种投枪顺序。**B / N** 取一段，两人从同一状态出发。[下载双语讲义、338 个分段和 Java 复验程序](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/CUTLINE-Splits.zip)。

Open **Versus.exe** and press **3**, then **Enter**. Hold **W + Space** and **I + comma**. Tap **E / O** at each gate. For a different challenge choose **2**, then **F6** and **Space** to loop a move at half speed. Race the same leg with **B / N**.

## 键盘首通 / Keys Only

[![雪盲教学，侧栏显示路线，底栏显示按键和中英文动作](Gallery/keys.jpg)](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/Keys-Only.mp4)

**[看 100 秒首通教学 / Keys Only](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/Keys-Only.mp4)** · 0:00 雪盲 · 0:29 断层 · 0:51 终钟 · 1:28 雪盲 S 级 · [重拍影片 / Render with Java](Make/README.md)

**手离开鼠标，能跑完哪几关？** 先试 `CUTLINE.exe`，选 **3 → 1**。等计时归零，按住 **W + 空格**，从 **1/6** 到 **5/6** 每过一道门就轻点一次 **E**。想看换枪，选 **2 → 1**，按住 **W + G**，翻上第一根横木后松手。

| 下载 | 打开方式 | 里面有什么 |
| --- | --- | --- |
| [11 份键盘录像](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/CUTLINE-Keys.zip) | 拖一份 `.ctape` 到 `CUTLINE.exe` 主菜单 | [断层全部六关、雪盲四条路线、终钟第一关](Keys/README.md) |
| [4 份隐藏路线](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/CUTLINE-Four-Routes.zip) | 拖一份 `.mazerun` 到 `Workshop.exe`，核对槽位再按回车 | [四张步行路线不通的迷宫，原图都可以无伤通关](Workshop/PLAY.md) |

这两种录像都能按 **I** 看操作、**B** 接手。练习从录像当前的速度和位置开始。主游戏按 **V** 从头竞速，工坊按 **G** 竞速。工坊录像包含地形，原来画过地图时可以先按 **X** 保存副本。

## 走不通？ / No Footpath

[![屋顶上的封印，图中同步绘制玩家高度和路线](Gallery/flight.jpg)](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/No-Footpath.mp4)

**[看 60 秒课堂实机 / Watch the one-minute film](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/No-Footpath.mp4)** · 0:03 四向步行 · 0:24 低顶滑铲 · 0:34.5 飞檐 · 0:45 单格开路 · [重拍影片 / Render with Java](NoFootpath/README.md)

从 6,144 张自动编辑的地图中，6,127 张步行可达，13 张还需破障。剩下的 4 张在不修改地形的情况下也能跑通。[看解法与实验](Workshop/LAB.md) · [用 Java 复验](Workshop/README.md)

## Keys only and hidden routes

[Get the game](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip) and extract it. Both packs use simulated controls in the desktop game.

- [First clears](Keys/README.md) contains eleven keyboard runs. Drop one `.ctape` on the **CUTLINE.exe** home screen. Press **I** to inspect, **B** to take over or **V** to race.
- [Four hidden routes](Workshop/PLAY.md) contains four mazes with no ordinary walking route. Drop one `.mazerun` onto **Workshop.exe**. Check the slot number before confirming. **I** opens replay, **B** takes over and **G** races the recording. [Reproduce the experiment in Java](Workshop/README.md).

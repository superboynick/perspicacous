# 工坊实机录制

[播放 40 秒工坊教学](https://github.com/superboynick/perspicacous/raw/refs/heads/media/Workshop.mp4) · [在工坊里跟着做](../../docs/WORKSHOP.md) · [离线逐帧观看](https://github.com/superboynick/perspicacous/archive/refs/heads/media.zip)

先把一块木障换成高墙，看看金色路线为什么绕远了十格。接着载入「钥匙孔」，只用两个键跑完。最后在「天际线」的第四钩前一刻接手，试试不开枪能不能通关。

[![天际线第 81 步，第二次钩索起飞。右侧标出高度和出钩时机](../../docs/images/tour.jpg)](https://github.com/superboynick/perspicacous/raw/refs/heads/media/Workshop.mp4)

成片为 1920 × 1080，每秒 60 帧，共 2,400 帧，带立体声和[五个章节](workshop-chapters.txt)。[WorkshopTour](WorkshopTour.java) 在进程内模拟输入，使用临时档案，从隐藏的 OpenGL 后缓冲区读回 1600 × 900 画面。录制不抓桌面，不移动系统鼠标，也不启用音频设备。

[WorkshopFilm](WorkshopFilm.java) 用 Java2D 在游戏画面右侧画路线和高度曲线，在下方显示按键与中英文提示。天际线的曲线从游戏重跑 442 个物理步得到。四次出钩在第 1、81、221、253 步，接手点在第 252 步。每个章节从一个视频关键帧开始，便于在放映室跳转。

## 重录

在 Windows 安装 JDK 17 或 21，解压[含工坊的游戏包](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip)。在脚本所在目录打开 PowerShell。把 `-Lib` 改成解压后含有 `cutline-1.0.0.jar`、`workshop-1.0.0.jar` 和依赖的 `app` 目录。可用 `-Jdk` 指定 JDK 根目录。每次选择一个未创建过的 `-Output` 路径。

先跑一遍输入验证。需要可运行游戏的图形驱动。`-Proof` 仍然跑完全部 2,400 帧，输出时间表、事件和原始截图，可跳过音视频工具的安装。

```powershell
.\CaptureWorkshop.ps1 -Lib ..\..\release\CUTLINE\app -Output .\workshop-test -Proof
```

要导出影片，另需 Python 3.12、NumPy、`py` 启动器、FFmpeg 和 ffprobe。FFmpeg 需支持 libx264rgb、libx264、AAC、addroi、setparams 和 h264_metadata。预留约 1 GB 空间。

```powershell
.\CaptureWorkshop.ps1 -Lib ..\..\release\CUTLINE\app -Output .\workshop-film
```

成片在 `workshop-film\Workshop.mp4`。脚本自动核对长度、帧数、BT.709 色彩标记、声道数和章节数。其余素材在 `workshop-film\capture` 下。

| 文件 | 用途 |
| --- | --- |
| `master.mp4` | 无损 RGB 母片，H.264 High 4:4:4 Predictive，完整色阶，无音轨 |
| `preview.mp4` | 通用预览片，H.264 YUV420p，BT.709，电视色阶，无音轨 |
| `marks.tsv` | 40 个时间标记，末行是片尾边界 |
| `events.csv` | 游戏实际发出的 57 个音效事件，逐一对照物理重演获得所在步、画面帧和坐标 |
| `master.tsv` | 按画面帧排列的配乐切入和动作音效，供 [reel.py](../sound/reel.py) 混音 |
| `master.wav` | 44.1 kHz 立体声，40 秒，每声道 1,764,000 个采样 |
| `frames.csv` | 逐帧界面、地图、按键和游戏内时钟。`source` 为当时选中的路线，`mode` 区分亲自试跑、接手练习和示范 |
| `stills` | 从 37 个原始画面直接读回的 PNG |
| `profile` | 本次独立临时档案，含按 X 导出的钥匙孔挑战 |

## 剪辑点

帧号从 0 开始，取该帧的显示时刻。游戏每秒推进 120 个物理步，原速时一帧两步。结果界面会在触发胜利的那一帧出现。下表按首尾都包含的帧号写。

| 帧号 | 操作与画面 |
| --- | --- |
| 0–359 | 第 1 槽，步行 26 格。90 按 Tab，破障后 16 格。192 在第 9 列第 8 行左击换成高墙，绕路 26 格。278 按 Z 恢复 16 格。坐标从零开始 |
| 360–609 | J 打开挑战书，480 选 1，534 回车导入钥匙孔 |
| 610–921 | 回车进入试跑，708 按 Shift + F，719 第二枪破印，720 过关并写入临时档案，810 按 X 导出挑战 |
| 922–1099 | I 复盘本局，946、958 两次按向下键，984 按空格，1035 播完。用工坊内置的四分之一速显示全部 26 步 |
| 1100–1349 | 回到编辑器，1140 按 J 看已点亮的首枚标记，1200 选 3，1250 回车导入天际线 |
| 1350–1655 | I 复盘高手，1404、1458、1512、1566 按右方括号，依次到第 1、81、221、253 步。1620 按逗号退回第 252 步 |
| 1656–1903 | B 接手，游戏时钟等在 2.100 秒。1734 用 W + G 起步，1768 化魔并冲刺，1791、1814 再次冲刺，1828 练习结束。练习不写个人成绩 |
| 1904–1991 | 两次 Esc 回到编辑器 |
| 1992–2255 | V 看完整高手示范，2035 开跑。2035、2075、2145、2161 四次出钩，2195 化魔，2213 和 2232 撞倒守卫，2255 通关。442 步，3.683 秒 |
| 2256–2399 | 保留结果画面，供后期剪辑 |

钥匙孔和天际线都载入第 1 槽。课程编号和槽位独立。录像中的挑战导出文件名由游戏分配。重录时文件名、生成路线何时出现在侧栏及压缩结果可能变化。程序会核对三个实际跑动段的游戏事件、角色位置与朝向，以及各操作段的关键时刻。

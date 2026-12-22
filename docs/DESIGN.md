# 终钟 / LAST BELL

## 定案

玩家是替山城送回铜铃的面具信使。穿行六座山城迷宫，依任意顺序击破青色封印，再赶到金色钟门。封印既是目标也是牵引点。射击可以省掉一段路，钩过去可以穿过开阔地，两种选项互斥。追猎者在回廊里截路，跑得快的人可以绕开，熟练玩家也能蓄力化魔反击。一次重来保留对路线的记忆。

仓库的初始内容只有项目名。按 CSA 课程采用 Java 17，逻辑可脱离窗口和音频运行，libGDX 与 LWJGL 负责桌面输入、声音和图形。地图是二维字符数组，碰撞、镜头、瞄准、遮挡、弹道与网格渲染使用三维空间。固定步进模拟，鼠标直接控制视角，不给转向加入追随延迟。代码、地图、角色、插画与声音独立制作。

## 设计依据

- [公开的 PC 版分发清单](https://steamdb.info/depot/1876591/)列出了 Unity 程序集、Input System 与通用渲染管线。由此可判断《I Am Your Beast》的 PC 版使用 Unity。不能据此确定控制器、阻尼或移动参数。
- [Xbox Wire 对主创与关卡设计师的采访](https://news.xbox.com/en-us/2025/06/25/i-am-your-beast-lets-ask-the-developers/)解释了短关计时、重跑、探索捷径和获得 S 级之间的关系。[Steam 官方页](https://store.steampowered.com/app/1876590/I_Am_Your_Beast/)也强调可重玩的场地和漫画表现。把关卡当作能练熟的动作序列，让玩家自己找快线。
- [Destructoid 的实玩观察](https://www.destructoid.com/reviews/review-i-am-your-beast/)描述了在前进中接取道具的便利。[Video Games Are Good 的实玩记录](https://www.videogamesgood.com/post/review-revenge-best-served-bloody-i-am-your-beast)提及掉头、快速重试和结算轨迹。我们让奖励在移动中生效，用声音和轮廓即时确认。
- [Dark Deception 官方介绍](https://store.steampowered.com/app/332950/Dark_Deception/)展示了迷宫追赶的压力。这里只采用空间压力，让射击与路线决策维持主动权。

## 开发与验收

1. 并行制作六张手工地图、独立音乐、原画和输入模拟，检查地面路线与捷径。
2. 首关先验证手感，目标巡航 10 m/s、约 0.1 秒起速、离地宽容和提前跳输入、滑铲、牵引、冲刺、掉头、低延迟开火。这些数值是本作的试调目标。
3. 用真实三维网格制作檐瓦、山景、纸灯和武器。朱红表示威胁，青色表示封印，钟门金色，靠轮廓与图形辅助色彩辨识。
4. 以首个有效动作起表、入门停表，提供单键重来、分段、个人纪录和路线复盘。每关都可直接进入。
5. 自动通过六关并检查不同帧率、碰撞、存档和状态切换。离屏截图检查界面与画面，在 Windows 测试离线发行包。

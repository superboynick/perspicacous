# 八条键盘路线

每个 `.mazerun` 都包含一张地图和按键回放。表格中相同编号的路线使用同一张图和同一槽位。读入时工坊会重新模拟通关过程。对照 [三封挑战书](README.md) 可以先练操作，再计时。

| 槽位 | 回放 | 物理步 | 用时 | 给自己的限制 |
| ---: | --- | ---: | ---: | --- |
| 1 | [01-Keyhole](01-Keyhole.mazerun) | 26 | 0.217 秒 | 同时按 Shift 和 F |
| 1 | [01-OneShot](01-OneShot.mazerun) | 26 | 0.217 秒 | 先撞门再开一枪 |
| 2 | [02-Fork](02-Fork.mazerun) | 347 | 2.892 秒 | 先右后左，走左边撞开三扇木门 |
| 2 | [02-Intact](02-Intact.mazerun) | 542 | 4.517 秒 | 先左后右，保住所有木门 |
| 2 | [02-OneDash](02-OneDash.mazerun) | 501 | 4.175 秒 | 只在掉头时冲刺一次 |
| 3 | [03-Skyline](03-Skyline.mazerun) | 442 | 3.683 秒 | 四钩、三次冲刺，两名守卫全撞倒 |
| 3 | [03-NoDash](03-NoDash.mazerun) | 526 | 4.383 秒 | 四次钩索，全程不用冲刺 |
| 3 | [03-TwoHooks](03-TwoHooks.mazerun) | 671 | 5.592 秒 | 只用 W、G 和 E 三个键 |

## 手动复现

默认键位。下表的数字是从开跑算起的第几次输入，每秒 60 次，从 0 开始。把数字除以 60 就是秒数。`02` 的原地转头在计时前完成，所有后续转向只用 Q。按住列里的移动和开火键时，在对应时刻点按右列的动作键。

| 路线 | 按住 | 点按 |
| --- | --- | --- |
| 01-Keyhole | 从 0 开始 F | 0 Shift |
| 01-OneShot | 从 5 开始 F | 0 Shift |
| 02-Fork | 开跑前向右转约 90°。0 起 W + F，100 换 D | 0 G，24 Q + Shift，64 G，100 E + Shift，122、144、166 Shift |
| 02-Intact | 开跑前向左转约 90°。0 起 W + F，100 换 A，178 换 S | 0 G，24 Q + Shift，64 G，100 E + Shift，122、144、166、178、200、222、244、266 Shift |
| 02-OneDash | 开跑前向右转约 90°。0 起 W + F，120 换 D | 0 G，25 Q + Shift，75 G，120 E |
| 03-Skyline | 全程 W | 0、40、110、126 G，160 E + Shift，183、206 Shift |
| 03-NoDash | 全程 W | 0、40、110、126 G，160 E |
| 03-TwoHooks | 全程 W | 0、40 G，235 E |

岔路先左后右的跑法在第 178 次输入就能再次冲刺，靠的是右上角的补给。先让角色吃到补给再改按 S。输入时刻只供参考，实际游戏中也可以根据封印碎裂、冲刺恢复和补给触发来调整节奏。

这些路线由程序模拟键盘并交给游戏操作和物理逻辑录制。它们都在六个槽位完成了不受伤的通关测试。

The numbers in the input chart refer to 60 Hz keyboard samples, starting at zero. Divide by 60 for seconds. The game simulates two physics steps per sample. **01-OneShot** dashes through the plank first, then fires once. **02-Intact** takes the left seal first and leaves all planks standing. **02-OneDash** only dashes on the turn. **03-NoDash** uses four hooks, while **03-TwoHooks** needs only W, G and E.

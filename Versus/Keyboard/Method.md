# 验证方法 / How to read the results

## 开局采样 / Opening tests

[FirstTurns.java](src/bell/FirstTurns.java) 在 30、60、120、144、165、240、360 Hz 模拟刷新，物理始终以 120 Hz 运行。按键时长先按各刷新率四舍五入到帧。开局前调用正式的倒计时输入逻辑。终钟和雪盲每步都对照两边位置、视角、受伤和目标记录，每对只记一行。断层两侧策略不同，每对记两行。

The virtual display runs at 30, 60, 120, 144, 165, 240 and 360 Hz, with physics fixed at 120 Hz. Each hold is rounded to a whole display frame. The regular countdown input path runs first. Last Bell and Whiteout compare both players every tick and log one row per pair. Breakline varies the two strategies and writes two rows.

| 场景 / Scene | 组合 / Samples |
| --- | --- |
| 终钟 / Last Bell | 6 关 × 7 刷新率 × 21 组。开局键保持 100–600 ms，每次增加 25 ms，然后换前进键，统计到 1 秒。<br>6 courses × 7 rates × 21 holds. Hold the opening chord for 100–600 ms in 25 ms steps. Switch to forward and count the first second. |
| 雪盲 01 / Lift Pass | 起步 900–1300 ms，间隔 50 ms。松键等 250、400 或 550 ms。左转 220–380 ms，间隔 20 ms。再等 0、100 或 200 ms，投掷键保持 75 ms。从再投开始约 1.35 秒时检查。<br>Start for 900–1300 ms in 50 ms steps. Wait 250, 400 or 550 ms. Turn left for 220–380 ms in 20 ms steps. Wait 0, 100 or 200 ms and tap throw for 75 ms. Check about 1.35 s after starting the second throw. |
| 断层 / Breakline | 6 关 × 7 刷新率 × 8 种反应时间 × 4 种松键时长。过门后 100–450 ms，间隔 50 ms，点复位 75 ms。左侧持续前进，右侧在点复位时松开前进 100、200、300 或 400 ms。两人都按住跳跃。<br>6 courses × 7 rates × 8 reactions × 4 releases. Tap reset for 75 ms, starting 100–450 ms after the gate in 50 ms steps. Keep jump held. P1 holds forward. P2 releases forward for 100, 200, 300 or 400 ms during the reset. |

不同毫秒值可能落在同一显示帧。2,835 是 5,103 中取出的子集。断层左侧的 336 种设置各重跑四次，确认右侧操作不改变左侧成绩。没有模拟物理键盘冲突、系统输入延迟或随机掉帧，实机请先用 F1 试键。

Different millisecond values can round to the same frame. The 2,835 cases are a subset of the 5,103. Breakline repeats each of P1's 336 settings four times to check for interference from P2. The tests cover virtual input. Hardware rollover, OS latency and random stalls require separate testing. Use F1 to check your keyboard.

## 回放与练习 / Replays and practice

- [TwinKeysChecks](src/bell/TwinKeysChecks.java) 覆盖倒计时、失焦、短点、单人鼠标与双路镜像。每次测试 88 次完赛、151,882 步镜像输入。<br>Countdown, focus loss, taps, solo mouse control and mirrored input across 88 finishes and 151,882 steps.
- [ReplayKeys](src/bell/ReplayKeys.java) 核对 36 条内置路线的全部按键切换点和重新录制的字节。原键谱 `before_tick` 在该步执行前采样，时间为 `(n−1)/120`。<br>All 36 built-in routes are re-recorded and compared byte for byte. Original `before_tick` rows measure the state before step n at `(n−1)/120`.
- [WatchReview](src/bell/WatchReview.java) 比较整段播放、直接定位、从前一步和前半秒播放。回放表按第 n 步执行后的 `n/120` 计时。画面坐标为玩家脚下位置，`Splits.tsv` 坐标为目标位置。<br>Full playback, direct seeks and approaches of one and 60 ticks agree. The review tables use `n/120` after tick n. They locate the player's feet. The split table locates the objective.
- [DrillKeys](src/bell/DrillKeys.java) 用同一原始分段起点开两条真人跑道，靠虚拟按键完成。倒计时先准备移动和动作，起跑再转镜头。所有目标及终点步数一致，段末 X、Z 误差小于 0.001 米。自由俯仰会受接手前抬头状态影响，最大差 5.640°，出现在雪盲 02 进阶线第三段。<br>Two live lanes start from one segment seed. The virtual players hold movement and action keys before the gun and begin steering on the first live tick. All finish ticks and objective records match, with horizontal endpoint error below 0.001 m. Pitch remains free. The largest difference was 5.640° on Push's third Cut Bank leg after manual pitch input.
- [Spotlights](src/bell/Spotlights.java) 通过隐藏窗口验证实际菜单、半速播放和练习接管。`-cue` 是 F6 定格，`-map` 是地图，`-clean` 保留正常速度表与计时。画面只供查看，各显卡无需逐像素一致。<br>The optional hidden renderer drives the actual menus, half-speed loops and practice handoffs. `-cue` is the F6 freeze frame, `-map` shows the map and `-clean` keeps the regular speed and time HUD. Screenshots support visual inspection across differing GPUs.

[VerifyRelay.java](src/bell/VerifyRelay.java) 按 UTF-8 逐行对照八份参考表。若版本改变，先查看报告中第一处差异。<br>Eight UTF-8 reports are checked line by line. If a build differs, inspect the first reported mismatch.

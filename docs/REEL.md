# 录制 CUTLINE 实机短片

## 锁魂井

[出拳夺刀完整录像](https://github.com/superboynick/perspicacous/raw/refs/heads/media/The-Well.mp4) 为 1920 × 1080、60 帧。用下列命令录制同一条路线，需要 JDK 17 或 21、FFmpeg 和带 NumPy 的 Python。使用空输出目录。

```powershell
.\gradlew.bat captureReel -PreelCourse=well-fists "-PreelDir=build/well-fists"
python tools/sound/reel.py build/well-fists/cutline.tsv build/well-fists/well.wav --video build/well-fists/cutline.mp4
ffmpeg -i build/well-fists/cutline.mp4 -i build/well-fists/well.wav -c:v copy -c:a aac -b:a 192k -movflags +faststart build/well-fists/The-Well.mp4
```

也可以把 `well-fists` 换为 `well-drop`、`well-kick`、`well-steel`、`well-disarm` 或 `well-flank`。画面内计时按 120 Hz 模拟步计算。影片包含开场、打击停顿和结算页。声音按游戏实际发出事件的帧、音量和声像重混，音乐连续播放。

### 武器操作演示

[看片中的九个动作](https://github.com/superboynick/perspicacous/raw/refs/heads/media/Well-Arsenal.mp4)。前四段用 0.5 倍速度，最后一段保留游戏自身的慢放。剪辑共 1,606 帧，时长 26.77 秒。音轨保留原录制的 142 条效果音事件和声像。

在项目根目录运行以下命令。使用支持 libass 的 FFmpeg，确保输出目录还未创建。脚本用随游戏附带的字库绘制按键说明。路线更新后，如果关键动作的帧号变化，脚本会停止并指出需要重新核对的位置。

```powershell
foreach ($route in 'drop','kick','steel','disarm','fists') {
    .\gradlew.bat captureReel "-PreelCourse=well-$route" "-PreelDir=build/clips-$route"
    if ($LASTEXITCODE) { throw "Capture failed on $route" }
}
python tools/demos/WellFilm.py build/clips build/weapon-film
```

## 三个原版世界

[观看实机短片](https://github.com/superboynick/perspicacous/raw/refs/heads/media/CUTLINE.mp4) · MP4 · 1280×720 · 60 帧每秒 · 约 44 MB

成片长 68 秒，共 4,080 帧。60 秒为游戏实机画面，另外 8 秒为章节标题和片尾。场景、手部动作、敌人、粒子、准星和计时器都来自游戏的正常绘制流程。跑法由自动测试驾驶器输入，使用相同的碰撞和命中判定。角落显示的时间属于该段游戏。不同关卡之间有剪切。

| 位置 | 内容 |
| --- | --- |
| 00:00 | 雪盲，落木坡最后两次借树弹跃 |
| 00:03 | 雪盲，冰面滑铲、投掷和空中夺械。标有 `0.5x` 的三段以一半速度播放 |
| 00:19 | 终钟，牵引越过屋檐、夜市化魔、穿过炉心钟门 |
| 00:35 | 断层，连续跑墙、风口起飞、磁轨冲线 |
| 00:52 | 回到雪盲，运木列车、极光索道与最后一扇救援门 |
| 01:05 | 片尾 |

## 比较三条原速路线

新手先点「双键开局」。[35 秒短片](START.md)展示三关的起手、换键和松手时机。下方键帽随输入亮起，右下角标出慢放倍数和定格。成片为 1600 × 900，使用新版本的发行包[单独录制](../tools/demos/README.md)。

把[离线放映室](https://github.com/superboynick/perspicacous/archive/refs/heads/media.zip)完整解压，用 Chrome 或 Edge 打开 `index.html`。播放器和影片都在本地。三条完整示范均取自每个世界的第六关，下面的分秒数是游戏里的计时。每条录像的片头和结算加起来另有约 4 秒。

| 影片 | 关内成绩 | 值得慢看的动作 |
| --- | ---: | --- |
| [日蚀钟楼](https://github.com/superboynick/perspicacous/raw/refs/heads/media/Last-Bell.mp4) | 29.175 秒 | 在第二枚封印处化魔，牵引接冲刺 |
| [极点失联](https://github.com/superboynick/perspicacous/raw/refs/heads/media/Whiteout.mp4) | 19.367 秒 | 空中接住装备，后半段用一发电弧击落两架无人机 |
| [风眼尽头](https://github.com/superboynick/perspicacous/raw/refs/heads/media/Breakline.mp4) | 32.058 秒 | 贴墙过弯，借磁轨和两处风口越过港口 |

「三路同看」共用一条时间轴，较短的录像停在结算页。点击片名放大，再点「三路同看」回到同一刻。播放速度可选 0.5×、1× 和 2×。按空格暂停，用左右方向键跳 2 秒，用逗号和句号逐帧查看。按 M 打开声音，F 切换全屏。想自己接手，进入游戏选关后按 V 看示范，再按 B 开始练习。

## 从源码生成

游玩无需安装以下录制工具。自行导出影片需要 JDK 17 或 21、可用的 OpenGL 驱动、带 libx264 和 AAC 编码器的 FFmpeg、ffprobe，以及带 NumPy 的 Python 3。默认输出 1920×1080。下面用 PowerShell 生成 960×540 预览。每次导出选一个新的目录，以保留之前的素材。

```powershell
.\gradlew.bat captureReel '-PreelWidth=960' '-PreelDir=build/preview'
py -3.12 tools/sound/reel.py build/preview/cutline.tsv build/preview/cutline.wav --video build/preview/cutline.mp4
ffmpeg -n -i build/preview/cutline.mp4 -i build/preview/cutline.wav -map 0:v:0 -map 1:a:0 -c:v copy -c:a aac -b:a 192k -movflags +faststart build/preview/CUTLINE-mix.mp4
```

第一步使用隐藏的游戏窗口，把自己的帧缓冲送给 FFmpeg，不录桌面。第二步检查帧数，按事件时间线混入 [原声和音效](AUDIO.md)。最后一步保留原视频并加入音轨。

## 录一条完整示范

加上 `-PreelCourse=世界-关卡` 就能单独录制任意一关。例如 `2-5` 代表雪盲的第五关。录制从起点静止 1.5 秒开始，按 120 Hz 执行该关的示范输入，每 2 步画一帧，奇数步的最后一帧只走 1 步。冲线后显示 2.5 秒结算和路线图。生成的纪录留在新建的录制目录里，玩家资料不受影响。

```powershell
.\gradlew.bat captureReel '-PreelCourse=2-5' '-PreelWidth=1280' '-PreelDir=build/whiteout-five'
```

用上面相同的混音和合成命令，把目录名替换为 `build/whiteout-five`。这种模式使用关卡自己的音乐，全程原速，无剪切。

## 调整镜头

[Showreel.java](../src/test/java/bell/Showreel.java) 里的 `EDIT` 表决定剪辑。每个 `shot` 指定世界、从零开始的关卡号、已走过的步数和最后一步。选偶数步作为切点。游戏每秒模拟 120 步，正常速度每帧前进两步，慢放每帧一步。每一步的声音都会在下一步清空事件前记录。

每段开头先模拟最多 72 步，用来恢复近处的动作和粒子。每个输出帧对应 44.1 kHz 音频的 735 个采样帧。改变总片长后要同步更新最后的帧数断言。片头标题使用 [ReelCards.java](../src/test/java/bell/ReelCards.java) 和游戏的三张原创封面。

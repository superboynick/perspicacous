# CUTLINE 声音设计与混音报告

锁魂井和三个原有世界共用入口和界面提示音。进入场地后，脚下的材料、动作节拍和成功提示都会变化。即使已经转身，玩家也能从声音分辨击中、击破和接住武器，或在高速移动时确认自己已搭上滑轨。

全部 9 首乐曲与 87 个音效由项目乐谱和合成器生成，没有使用外部采样、现成音乐或语音。游戏直接读取 [audio 资源目录](../src/main/resources/audio/)，游玩无需声音制作工具。配乐合计 9 分 08.3 秒，音频资源共 11.97 MiB。

## 音乐

各曲均为 44.1 kHz 双声道 Ogg Vorbis。表中响度与真峰值由 FFmpeg 对最终文件解码测得。接缝一列是同一声道首尾采样的最大幅度差，数值越低越好。

| 乐曲 | 场景 | BPM | 时长（秒） | 响度（LUFS） | 真峰值（dBTP） | 接缝（dB） |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| 三扇窗 · `cutline.ogg` | CUTLINE 入口 | 108 | 53.333 | −20.7 | −8.3 | −87.5 |
| 山门余响 · `menu.ogg` | 终钟和锁魂井选关 | 80 | 60 | −21.5 | −7.9 | −65.4 |
| 踏瓦 · `chase.ogg` | 终钟 1–2 与锁魂井 | 150 | 64 | −18.3 | −7.2 | −81.4 |
| 隔岸鸣金 · `middle.ogg` | 终钟 3–4 | 160 | 60 | −18.2 | −8.2 | −80.0 |
| 蚀日 · `fury.ogg` | 终钟 5–6 | 168 | 57.143 | −18.2 | −8.0 | −63.4 |
| 等压线 · `snowfall.ogg` | 雪盲选关与 1–3 | 135 | 64 | −18.9 | −8.5 | −63.1 |
| 九号旋翼 · `avalanche.ogg` | 雪盲 4–6 | 175 | 65.829 | −18.3 | −8.1 | −88.5 |
| 白浪尾迹 · `wake.ogg` | 断层选关与 1–3 | 128 | 60 | −18.4 | −7.5 | −82.7 |
| 飞驰起跑 · `redline.ogg` | 断层 4–6 | 180 | 64 | −18.2 | −8.4 | −80.0 |

**CUTLINE** 用摇摆的电钢琴和闷音贝斯引出五音主题。中段换成合成铜管，最后把高八度玻璃音叠回主旋律。

**LAST BELL / 终钟** 用风、长钟音和气鸣旋律描绘山城。追逐从切分鼓点间的短拨弦开始，中段让左右两侧的铜铃与木击应答，最后用相邻半音与 3＋3＋2 的鼓组加快节奏。

**WHITEOUT / 雪盲** 先让玻璃打击声以三音一组落在半速鼓点上。进入后半程，低音由两层失谐旋翼合成，铜管音向下滑动，密集切分的小鼓从两侧推进。中段抽掉主要鼓点，留出四小节让环境与来袭提示更清楚。

**BREAKLINE / 断层** 从港口的四拍底鼓、木琴和错开的和弦开始。后半程切到八度交替的贝斯，主旋律跨两小节连续上行，间奏改用短促的脉冲音琶音。

[循环混音器与终钟乐谱](../tools/sound/score.py)把跨过终点的音符、延迟和混响写回循环开头，接缝位于第一个重拍之前。[入口、雪盲与断层乐谱](../tools/sound/collection.py)使用[独立的合成器和鼓组](../tools/sound/studio.py)，各曲拥有固定随机种子。

## 单次音效

[播放代码](../src/main/java/bell/Soundtrack.java)按 [游戏事件](../src/main/java/bell/game/Cue.java)选择 44.1 kHz、16 位单声道 PCM WAV。每个场地轮换四个脚步声。表格省略 `.wav` 扩展名，雪盲文件加 `snow_` 前缀，断层加 `port_` 前缀。

| 场景 | 事件与文件名 | 声音提示 |
| --- | --- | --- |
| 通用 | `ui confirm ready restart bell` | 悬停、确认、起跑、重开、钟鸣 |
| 终钟 | `foot1–4 jump land slide dash grapple boost` | 瓦面、起落、滑铲、冲刺、牵引和加速 |
| 终钟 | `fire impact hit shatter parry` | 墙面闷响、命中拨弦、碎片和格挡 |
| 终钟 | `hunt strike hurt death` | 追猎者靠近、扑击与受伤 |
| 终钟 | `seal charged demon locked exit win` | 双铃取印、四音蓄满、低鼓化魔与钟门提示 |
| 锁魂井 | `pick_gun pick_knife toss_gun toss_knife dry` | 枪身锁扣、刀背轻鸣、投枪、投刀和空仓提示 |
| 锁魂井 | `punch slash bash fly_kick stomp` | 拳风、挥刀、枪柄、飞踢和踏击 |
| 锁魂井 | `guard_aim guard_fire whiz slay bars` | 抬枪、守卫射击、擦身、击杀和开闸 |
| 雪盲 | `foot1–4 jump land slide dash charged` | 碎雪压实、气流、喷射与抓树弹跳 |
| 雪盲 | `grapple boost` | 投掷或召回的下滑声，磁力接住时的两次锁扣声 |
| 雪盲 | `fire0 fire fire2 fire3` | 依次为手套、闪锥、横切、电弧 |
| 雪盲 | `impact hit break parry` | 雪地吸声、机壳敲击、旋翼失速与冲撞 |
| 雪盲 | `hunt strike hurt death locked exit win` | 来袭、受伤、门禁、清空目标与成功撤离 |
| 断层 | `foot1–4 jump land slide dash` | 橡胶鞋底、钢面共鸣、贴地滑行与高速气流 |
| 断层 | `parry grapple boost seal` | 蹬墙、滑轨轮组、升空和穿门 |
| 断层 | `hunt hurt locked win` | 配速警告、跌落水声、手动复位和冲线 |

[基础合成器](../tools/sound/dsp.py)负责钟体模态、双弦、鼓皮和反射。[锁魂井音效](../tools/sound/well.py)、[终钟音效](../tools/sound/cues.py)与[雪盲、断层音效](../tools/sound/banks.py)按动作叠放声源，再以最响的 50 毫秒校准音量。87 个单次音效经四倍过采样，最大峰值为 −3.86 dB。

## 静音混音检查

[测试序列](../tools/sound/mix.py)在每首音乐的 0、11.35、27.19、42.71 秒各叠加同一组事件。终钟模拟同帧开火与命中、化魔后的高速连发。雪盲覆盖工具投接、双目标击破与抓树。断层覆盖连续踏步、滑轨、蹬墙、跌落与冲线。

测试按播放代码的事件增益叠加。音乐与音效默认设为 65% 和 85%，满音量时均为 100%。音乐播放增益上限取 0.70。为让同时发生的声音充分叠加，测试保持原速与居中声像，没有距离衰减。

| 测试场景 | 每次事件数 | 默认最高（dBTP） | 满音量最高（dBTP） |
| --- | ---: | ---: | ---: |
| 入口与终钟选关 | 8 | −11.1 | −8.6 |
| 终钟三段追逐 | 71 | −4.2 | −2.4 |
| 锁魂井密集交手 | 44 | −6.1 | −4.0 |
| 雪盲两段追逐 | 51 | −5.2 | −3.3 |
| 断层两段竞速 | 30 | −7.3 | −5.4 |

九首乐曲经游戏实际使用的桌面解码器读取后，样本数均精确对齐完整小节，首尾最大采样差为 23/32768。以上检查不播放声音，覆盖指定事件序列。实际设备、混响环境和其他操作组合下的听感仍需试听评估。

## 从源码重建

从仓库根目录执行。声音制作需要 `uv`、支持 `libvorbis` 的 FFmpeg 与 `ffprobe`。脚本固定 NumPy 2.2.6 和 SciPy 1.17.1，首轮联网运行会按需下载 Python 和依赖。只检查现有文件可运行以下命令。

```powershell
uv run --python 3.11 tools/sound/render.py --check
```

依赖进入本机缓存后，可离线重建。第一条命令在临时目录中验证全部文件并逐字节比较，保留当前游戏资源。后两条仅更新选定曲目或音效组。

```powershell
uv run --offline --python 3.11 tools/sound/render.py --verify-rebuild
uv run --offline --python 3.11 tools/sound/render.py --only snowfall
uv run --offline --python 3.11 tools/sound/render.py --only effects
```

需要重建并更新所有声音时，运行 `uv run --python 3.11 tools/sound/render.py`。[构建脚本](../tools/sound/render.py)先验证全部选定文件，再替换有变化的资源。在本机 Windows、Python 3.11 和 FFmpeg 8.1.1 环境中，96 个文件独立重建后逐字节一致。换用其他编码器版本可能改变压缩结果。

使用 JDK 和游戏构建依赖还能额外验证桌面解码。以下为 Windows 命令。

```powershell
.\gradlew.bat installDist
java -cp "build/install/cutline/lib/*" tools/sound/CheckDecoder.java
```

## 60 fps 宣传片混音

[离线合成器](../tools/sound/reel.py)需要 Python 3.12、NumPy 与 FFmpeg，检查实拍视频时另需 `ffprobe`。每帧视频对应 735 个立体声采样帧，时间从 0 起算。[示例时间线](../tools/sound/reel-example.tsv)为无表头 UTF-8 TSV，前五列依次是视频帧号、事件、无扩展名的资源名、线性增益、资源起播秒数。

- `beat` 从指定帧切换音乐，默认交叉淡变 9 帧。曲目播完后循环。
- `cut` 从本帧起用 5 帧停止音乐，保留音效。
- `fx` 从本帧开始叠加音效，同一帧可出现多次。锁魂井的 `fx` 另带第六列，表示 −1 到 1 的左右声像，0 为正中。旧版五列时间线仍可直接使用。
- `end` 的帧号等于总帧数，最后 15 帧淡出。例如 1200 帧视频的有效帧是 0–1199。`cut` 与 `end` 末三列填 `-`、`0`、`0`。

```powershell
py -3.12 tools/sound/reel.py tools/sound/reel-example.tsv build/reel.wav
py -3.12 tools/sound/test_reel.py
```

默认目标为 −16 LUFS，真峰值上限为 −1.5 dBTP。`--raw` 保留输入增益，不做母带调节。示例混音两次输出逐字节一致，时长 20 秒，共 882000 个采样帧，实测 −16.0 LUFS 和 −3.9 dBTP。

批量处理时，将同名的 60 fps 恒定帧率 MP4 和 TSV 放入 `build/reels`。以下命令先核对视频帧率与实际帧数，再生成同名 WAV、封装带声音的 MP4。使用 `-n` 保留已有成片。

```powershell
foreach ($file in Get-ChildItem -LiteralPath build/reels -Filter *.tsv) {
    $base = Join-Path $file.DirectoryName $file.BaseName
    py -3.12 tools/sound/reel.py $file.FullName "$base.wav" --video "$base.mp4"
    if ($LASTEXITCODE -ne 0) { throw "Check $base" }
    ffmpeg -n -i "$base.mp4" -i "$base.wav" -map 0:v:0 -map 1:a:0 -c:v copy -c:a aac -b:a 192k -movflags +faststart "$base-mix.mp4"
    if ($LASTEXITCODE -ne 0) { throw "Mux failed for $base" }
}
```

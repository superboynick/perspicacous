# 《终钟》声音设计

玩家转身时也要听得出上一枪发生了什么。打在墙上只有一声闷响，命中追猎者带有清脆的拨弦，击破封印则响起两个上行的铃音。化魔蓄满是四个向上的短音，真正变身时换成低鼓和逐渐失真的双声部。

全部声音由本项目的乐谱和合成器生成。没有外部采样、现成音乐或语音。游戏直接读取 [audio 资源目录](../src/main/resources/audio/)，无需安装声音制作工具。

## 四段循环

| 曲目 | 场景 | 速度 | 时长 | 综合响度 | 真峰值 |
| --- | --- | ---: | ---: | ---: | ---: |
| 山门余响 · `menu.ogg` | 主菜单 | 80 BPM | 60 秒 | −21.5 LUFS | −7.9 dBTP |
| 踏瓦 · `chase.ogg` | 第 1、2 关 | 150 BPM | 64 秒 | −18.3 LUFS | −7.2 dBTP |
| 隔岸鸣金 · `middle.ogg` | 第 3、4 关 | 160 BPM | 60 秒 | −18.2 LUFS | −8.2 dBTP |
| 蚀日 · `fury.ogg` | 第 5、6 关 | 168 BPM | 57.143 秒 | −18.2 LUFS | −8.0 dBTP |

主菜单用两层独立变化的风声、长钟音和气鸣旋律。第一段追逐把短拨弦放在切分鼓点之间。中段改为稳定的四拍底鼓，左右声场的钟和木击相互应答。最后一段反复使用相邻半音，低音和鼓组以 3＋3＋2 分组推动节奏。

[乐谱](../tools/sound/score.py)以四分音符为时间单位。尾部跨过小节线的音符、延迟和混响写回循环开头，接缝放在第一个重拍前。四首曲子均为 44.1 kHz 双声道 Ogg Vorbis。

## 单次音效

30 个音效均为 44.1 kHz、16 位单声道 PCM WAV。表中省略扩展名，增益是留给多个同时触发事件的混音建议，可按玩家设置继续调整。

| 使用场景 | 资源名称 | 建议增益 |
| --- | --- | ---: |
| 脚步轮换 | `foot1` 至 `foot4` | 0.30 |
| 起跳、落地、滑铲、冲刺、牵引、加速 | `jump` `land` `slide` `dash` `grapple` `boost` | 0.50–0.55 |
| 发射、墙面弹着 | `fire` `impact` | 0.46、0.25 |
| 命中、击碎、格挡 | `hit` `shatter` `parry` | 0.47 |
| 追击示警、攻击、受伤、死亡 | `hunt` `strike` `hurt` `death` | 0.50–0.55 |
| 取印、充能完成、化魔 | `seal` `charged` `demon` | 0.47、0.47、0.54 |
| 钟门锁定、开启、冲线 | `locked` `exit` `win` | 0.40、0.47、0.60 |
| 悬停、确认、起跑、重开、钟鸣 | `ui` `confirm` `ready` `restart` `bell` | 0.34–0.45 |

建议音乐增益设为 0.50–0.55。连续重试可保持同一首歌的播放位置，避免每次只听到开头几拍。脚步可以小幅随机变调，封印和钟门的正向提示宜保留音程。

## 重建与验证

从仓库根目录执行。需要 `uv`、支持 `libvorbis` 的 FFmpeg 和 `ffprobe`。脚本内指定 NumPy 与 SciPy 的版本。第一次运行可能需要下载构建依赖。

```powershell
uv run --python 3.11 tools/sound/render.py --check
```

去掉 `--check` 会覆盖并重新检查全部声音资产。也可单独重建指定曲目或音效组。

```powershell
uv run --python 3.11 tools/sound/render.py --only middle
uv run --python 3.11 tools/sound/render.py --only effects
```

[合成器](../tools/sound/dsp.py)负责钟体模态、双弦、鼓皮、气流和房间反射。[音效编排](../tools/sound/cues.py)组合这些声源，并以最响的 50 毫秒校准每个音效。[构建和检测脚本](../tools/sound/render.py)检查时长、格式、响度、真峰值、立体声相位和循环接缝。

可以额外用游戏实际采用的桌面解码器读取全部文件。下面的 Windows 命令需要 JDK 和 Gradle 构建依赖。

```powershell
.\gradlew.bat installDist
java -cp "build/install/last-bell/lib/*" tools/sound/CheckDecoder.java
```

在 Windows、Python 3.11 和 FFmpeg 8.1.1 环境中，两次独立构建产生的 34 个文件逐字节相同，合计约 5.16 MiB。桌面解码得到的四段循环均精确对齐完整小节，首尾最大采样差为 21/32768。单次音效经四倍过采样后最高约为 −4.17 dB。参考混音在四个音乐位置各叠加 71 次游戏事件，测得最高 −2.8 dBTP。检查过程没有播放声音，实际听感和玩家自选音量仍需试听评估。

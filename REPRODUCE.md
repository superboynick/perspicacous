# 跟着一次输入重建录像

[返回播放器说明](README.md)

`frames` 中每行是 1/60 秒的键鼠状态。首列从 0 编号。`dx` 和 `dy` 是整数鼠标增量，使用游戏默认灵敏度 100。后面的 0、1 分别表示松开和按住。`left` 和 `right` 是鼠标左右键，纯键盘文件另有 `lookLeft` 和 `lookRight` 两列方向键。输入在程序内模拟，控制器能预知场地和敌人状态。

## 第 743 步发生了什么

打开 [2-3.csv](frames/2-3.csv)，找第 371 帧。每帧控制两次物理更新，第 371 帧的第一次更新对应 `371 × 2 + 1 = 743`。这一帧按下左键，电弧一次击落两架无人机，分段表把第 4、5 个目标合为一段。两个物理步完成时是第 744 步，影片显示 `6.200` 秒。单独选择第 743 步时，数据表显示 `6.192` 秒。

[VerifyRivals.java](VerifyRivals.java) 使用内存键盘和鼠标按键调用发行版的 `Controls.read`。鼠标位移通过 `Runner.look` 进入。每一步依次经过冲刺缓冲、输入录制和正常关卡逻辑，终点立即停表。7 条路线在最后一个输入帧只走 1 步。程序从 `ghosts` 重新读取录像，逐步核对两种方式的坐标、朝向、事件和用时，最后比较整个录像文件的每个字节。

## 在 Windows 验证

把 [Windows 游戏](https://github.com/superboynick/perspicacous/archive/refs/heads/windows.zip) 和 [练习包](https://github.com/superboynick/perspicacous/archive/refs/heads/rivals.zip) 解压到同一个父目录。打开练习包的根目录，使用 JDK 17 或 21 和 PowerShell。如果你给游戏文件夹改过名，第一行改为对应的 `app` 路径。

```powershell
$app = (Resolve-Path ..\perspicacous-windows\app).Path
javac --release 17 -encoding UTF-8 -cp "$app/*" -d classes VerifyRivals.java
java "-Djava.awt.headless=true" -cp "classes;$app/*" bell.VerifyRivals . rebuilt.js
(Get-FileHash rebuilt.js).Hash -eq (Get-FileHash assets\races.js).Hash
```

第二个参数是要新建的数据文件。再次验算时可去掉 `rebuilt.js` 只做检查。预期输出为 **24 个 S、29,982 个输入帧、59,957 个物理步、763 次按下、220 个目标**。六条纯键盘路线和断层原关使用相同的过门顺序，因此 63 个计时门计入了两次。测试使用的 [Java 游戏源码](https://github.com/superboynick/perspicacous/tree/61ae786893da01dd25e455c76007dcd82a5564d2) 编译出的 `cutline-1.0.0.jar` 的 SHA-256 是 `216A179E35256A576854B3F68C7AEE4CCB2949016E17540320F1E06FC8BFBCD5`。

- `assets/races.js` 的 `pos[q]` 记录第 q 步结束后的 X、Y、Z 厘米数、偏航和俯仰弧度乘 10,000、水平厘米每秒。第 0 步采用回放预览的开局朝向。`input[f]` 是鼠标增量和按键位掩码，低位到高位与 CSV 一致。
- `events` 给出事件的物理步、类型、X 和 Z 厘米数，省略脚步及普通撞击。`legs` 给出结束步、首末目标序号和完成类型。`assets/study.js` 包含地图边界和每条路线的练习点。网页读取本地脚本、图像和影片，打开时无需联网或服务器。

## 生成俯视图

[地图导出代码](terrain/) 直接读取关卡几何。终钟按迷宫格描边，雪盲读取地形高度和带朝向的碰撞体，断层按桥面标高绘制。图中的树冠和滑轨边线稍加宽，方便小尺寸阅读。平面图向右为 X 正方向，向下为 Z 正方向，坐标单位为米。`bounds.json` 里四个值依次为最小 X、最小 Z、宽度和纵深。网页叠加角色的位置和朝向，不把高度当作平面坐标。

在上述 PowerShell 中继续执行。Python 3.12 步骤只使用标准库，会在 `terrain/svg` 生成 18 张图，另写出 `terrain/bounds.json`。播放器读取的原件保留在 `maps`。

```powershell
Push-Location terrain
javac --release 17 -encoding UTF-8 -cp "$app/*" -d classes Terrain.java SnowGeometry.java PortGeometry.java
java "-Djava.awt.headless=true" -cp "classes;$app/*" bell.Terrain
py -3.12 draw.py
Pop-Location
```

## 录一条第一人称影片

[CaptureRival.java](CaptureRival.java) 在隐藏的 OpenGL 窗口里重放单个幽灵，读取游戏自己的帧缓冲。需要 FFmpeg、ffprobe、Python 3、NumPy 和[游戏源码包](https://github.com/superboynick/perspicacous/archive/refs/heads/main.zip)。下面假设源码也已解压到同一个父目录。每次录制换一个新的输出目录。

```powershell
$src = (Resolve-Path ..\perspicacous-main).Path
javac --release 17 -encoding UTF-8 -cp "$app/*" -d classes CaptureRival.java
java -cp "classes;$app/*" bell.CaptureRival ghosts\2-3.ctape capture-23
py -3.12 "$src\tools\sound\reel.py" capture-23\master.tsv capture-23\master.wav --video capture-23\master.mp4
$filter = "scale=832:468:flags=lanczos,addroi=x=0:y=0:w=144:h=48:qoffset=-3/7,addroi=x=0:y=48:w=112:h=32:qoffset=-3/10,addroi=x=736:y=384:w=96:h=48:qoffset=-3/10"
ffmpeg -n -i capture-23\master.mp4 -i capture-23\master.wav -map 0:v -map 1:a -vf $filter -c:v libx264 -threads 4 -crf 22 -maxrate 2600k -bufsize 3600k -preset medium -g 24 -keyint_min 12 -pix_fmt yuv420p -colorspace bt709 -color_trc bt709 -color_primaries bt709 -c:a aac -b:a 96k -movflags +faststart capture-23\2-3.mp4
```

发布影片共 30,006 帧，H.264、832×468、每秒 60 帧、AAC 立体声。第 0 帧保留起点，影片第 i 帧对应 `min(2 × i, 终点步数)`。网页停在第 q 步时选择包含这个动作的第一帧，帧编号为 `ceil(q / 2)`。普通奇数步的影片时间会比数据表多一个物理步，约 8.33 毫秒。压缩时为主计时、分段和速度读数单独保留码率，减少数字残影。

压缩器版本和线程调度可能改变最终 MP4 的摘要。复现 2-3 时可以检查解码后的 836 帧。第 372 帧应显示 6.200，最后的第 835 帧应显示 13.908。播放时，支持视频帧回调的浏览器按实际显示的画面推进键位和地图，影片滚出屏幕后可以改用播放时钟。

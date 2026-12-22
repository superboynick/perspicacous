# 一步之差 / One more tick

[速查卡 PDF](https://github.com/superboynick/perspicacous/raw/refs/heads/main/docs/CUTLINE-Desk.pdf) · [课堂演示方法](https://github.com/superboynick/perspicacous/blob/main/docs/VERIFICATION.md)

想在游戏里试一遍，打开 `Versus.exe`，在选关页按 **2 → F6 → B**。记下左路原用时。按 **Backspace**，点一下主键盘英文句号，再按 **B**。两次取的是不同分段，完整录像的成绩不变。

要自动验证，请在 `Verification` 文件夹内运行下面的命令。把 `-App` 指向游戏的 `app` 目录。程序用隐藏的游戏窗口播放按键，保存中英文版第 855 和第 856 步的暂停画面与接管画面，共八张截图。每次使用一个新目录。

```powershell
.\Versus\Display\Check-OneTick.ps1 -App ..\CUTLINE\app -Output .\TickRun
```

[源文件](../../Versus/Display/OneTick.java)检查了正向和反向单步、当前段尾、完成目标和实际用时。实测 JDK 17 和 21 在同一台 Windows 电脑上的八对截图逐字节相同。[参考摘要](../../Versus/Display/OneTick.sha256)省略了自动生成的 `view-` 文件夹名。其他显卡的画面可能有差异。

To replay the experiment in the actual game, press **2 → F6 → B** in the VERSUS lobby. Read the target, press **Backspace**, tap the period key once, then press **B** again. The target changes at the first step after the hit. The above command automates both languages with a hidden window and in-process keys.

## Rebuild the four A4 pages

Run [desk_cards.py](desk_cards.py) from the [source tree](https://github.com/superboynick/perspicacous). Point the script at the variable TrueType edition of Noto Sans SC. The script uses the original game screenshots, the selection art and the fonts in the project. Only the print layout needs the full variable font. Opening the PDF works offline.

```powershell
python ..\Verification\Coaching\Desk\desk_cards.py "C:\Fonts\NotoSansSC[wght].ttf" .\build\desk
```

The build here used Python 3.12, ReportLab, Pillow, fontTools and pypdf. The last argument selects the output folder. The script checks the four pages, page sizes, link count and selected text. Review all four pages in color and grayscale after editing. Print pages 1 and 2 for Chinese or 3 and 4 for English in landscape, duplex, flip on the short edge.

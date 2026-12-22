"""Build the compact offline display font from a local NotoSansSC[wght].ttf.
Run with Python 3 and fonttools. The game loads the committed subset directly.
"""
from pathlib import Path
from sys import argv
from fontTools.ttLib import TTFont
from fontTools.subset import Subsetter
from fontTools.varLib.instancer import instantiateVariableFont

ROOT = Path(__file__).resolve().parents[1]
out = ROOT / "src/main/resources/fonts"
texts = (path.read_text(encoding="utf8") for path in (ROOT / "src/main/java").rglob("*.java"))
glyphs = set("".join(texts))
glyphs.update(chr(i) for i in range(32, 127))
glyphs.update("！·。…，、？！：—＋－％？《》『』【】（）°×↑↓←→ /中文")
glyphs = "".join(sorted(ch for ch in glyphs if ord(ch) >= 32))
font = TTFont(argv[1], recalcTimestamp=False)
sub = Subsetter()
sub.populate(text=glyphs)
sub.subset(font)
if "fvar" in font:
    instantiateVariableFont(font, {"wght": 730}, inplace=True)
glyphs = "".join(ch for ch in glyphs if ord(ch) in font.getBestCmap())
(out / "glyphs.txt").write_text(glyphs, encoding="utf-8")
font.save(out / "NotoSansSC.ttf")
print(f"Wrote {len(glyphs)} glyphs")

"""Build a superset of the campaign's font for the optional split-screen player (fonttools)."""
from pathlib import Path
from sys import argv
from fontTools.ttLib import TTFont
from fontTools.subset import Subsetter
from fontTools.varLib.instancer import instantiateVariableFont

root = Path(__file__).resolve().parent
assets = root / 'src/main/resources/fonts'
assets.mkdir(exist_ok=True, parents=True)
chars = set((root.parent / 'src/main/resources/fonts/glyphs.txt').read_text(encoding='utf-8'))
for path in (root / 'src/main/java/bell').rglob('*.java'):
    chars.update(ch for ch in path.read_text(encoding='utf-8') if ord(ch) > 127)
glyphs = ''.join(sorted(chars))
font = TTFont(argv[1], recalcTimestamp=False)
sub = Subsetter()
sub.populate(text=glyphs)
sub.subset(font)
if 'fvar' in font:
    instantiateVariableFont(font, {'wght': 730}, inplace=True)
missing = {ch for ch in glyphs if ord(ch) not in font.getBestCmap()}
if missing:
    raise ValueError(missing)
(assets / 'glyphs.txt').write_text(glyphs, encoding='utf-8')
font.save(assets / 'NotoSansSC.ttf')
print(len(glyphs), 'glyphs in the split-screen font')

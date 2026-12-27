# Convert OpenGP150 FONT_5X7 column bytes to a scalable font with a fixed 6x7 cell.
# Run with Python 3 and fonttools 4.58.0 from any directory.
from pathlib import Path
import re
from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont
from fontTools.pens.pointInsidePen import PointInsidePen

folder = Path(__file__).parent
rows = [bytes(int(v,16) for v in re.findall(r'0x([A-Fa-f0-9]{2})',line.split('//')[0])) for line in (folder/'FONT_5X7.rs').read_text(encoding='utf-8').splitlines() if '[0x' in line]
assert len(rows)==95 and all(len(row)==5 for row in rows)
fb=FontBuilder(1000,isTTF=True)
names={c:'uni%04X'%c for c in range(32,127)}
glyphs={'.notdef':TTGlyphPen(None).glyph()}
metrics={'.notdef':(600,0)}
for code,name in names.items():
    pen=TTGlyphPen(None)
    bits=rows[code-32]
    for y in range(7):
        x=0
        while x<5:
            if not (bits[x]>>y)&1:
                x+=1
                continue
            start=x
            while x<5 and (bits[x]>>y)&1: x+=1
            a,b,l,r=(6-y)*100,(7-y)*100,start*100,x*100
            pen.moveTo((l,a));pen.lineTo((l,b));pen.lineTo((r,b));pen.lineTo((r,a));pen.closePath()
    glyphs[name]=pen.glyph()
    metrics[name]=(600,next((i*100 for i,v in enumerate(bits) if v),0))
fb.setupGlyphOrder(list(glyphs))
fb.setupCharacterMap(names)
fb.setupGlyf(glyphs)
fb.setupHorizontalMetrics(metrics)
fb.setupHorizontalHeader(ascent=800,descent=-200,lineGap=0)
fb.setupNameTable(dict(familyName='GP LCD 5x7',styleName='Regular',fullName='GP LCD 5x7 Regular',psName='GPLCD5x7-Regular',uniqueFontIdentifier='GPLCD5x7-1.0',version='Version 1.0',copyright='OpenGP150 contributors. Converted from FONT_5X7.',licenseDescription='GPL-3.0-only',licenseInfoURL='https://www.gnu.org/licenses/gpl-3.0.html'))
fb.setupOS2(sTypoAscender=800,sTypoDescender=-200,sTypoLineGap=0,usWinAscent=800,usWinDescent=200,sCapHeight=700,sxHeight=500)
fb.setupPost(isFixedPitch=1)
fb.setupMaxp()
fb.save(folder/'lcd.ttf')
font=TTFont(folder/'lcd.ttf')
gs=font.getGlyphSet()
for code,name in font.getBestCmap().items():
    assert gs[name].width==600
    for x in range(6):
        for y in range(7):
            p=PointInsidePen(gs,(x*100+50,650-y*100));gs[name].draw(p)
            assert bool(p.getResult())==(x<5 and bool(rows[code-32][x] & (1<<y))), (code,x,y)
print('Verified all 95 glyphs, 3990 cell samples and 600-unit advances')

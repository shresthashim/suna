"""Rebuild Suna's SVG and VectorDrawable masters. No third-party artwork."""
from pathlib import Path
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'app/src/main/res'
BRAND = ROOT / 'brand'
INK, PAPER, SUN = '#131210', '#FFF7EA', '#FF7849'


def draw(name, width, height, strokes, android=True, bg=None, size=None):
    svg = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}">']
    xml = [f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{size or min(width,192)}dp" android:height="{size or min(height,192) if width <= 192 else round(192*height/width)}dp" android:viewportWidth="{width}" android:viewportHeight="{height}">']
    if bg:
        strokes = [(f'M0 0H{width}V{height}H0Z',bg,0)] + strokes
    for path, color, weight in strokes:
        if weight:
            svg.append(f'  <path fill="none" stroke="{color}" stroke-width="{weight}" stroke-linejoin="round" stroke-linecap="round" d="{path}"/>')
            xml.append(f'    <path android:pathData="{path}" android:strokeColor="{color}" android:strokeWidth="{weight}" android:strokeLineJoin="round" android:strokeLineCap="round"/>')
        else:
            svg.append(f'  <path fill="{color}" d="{path}"/>')
            xml.append(f'    <path android:fillColor="{color}" android:pathData="{path}"/>')
    svg.append('</svg>')
    xml.append('</vector>')
    for target, parts in [(BRAND/f'{name}.svg',svg)] + ([(RES/'drawable'/f'{name}.xml',xml)] if android else []):
        content = '\n'.join(parts)+'\n'
        ET.fromstring(content)
        target.write_text(content)


def disc(x,y,r):
    return f'M{x-r} {y}a{r} {r} 0 1 0 {2*r} 0a{r} {r} 0 1 0 {-2*r} 0'


# Three descending contours share one rising break.
grooves = [(f'M29 {y}C43 {y-23} 57 {y+8} 79 {y-16}',SUN,6) for y in (49,62,75)]
draw('suna',108,108,grooves)
draw('launcher',108,108,grooves,False,INK)
draw('suna_mono',108,108,[(p,'#FFFFFF',w) for p,_,w in grooves])
draw('suna_notification',24,24,[(f'M2 {y}C7.6 {y-9.2} 13.2 {y+3.2} 22 {y-6.4}','#FFFFFF',2.4) for y in (10,15,20)])

letters = [
    ('M30 12C26 5 8 5 8 14C8 23 30 18 30 28C30 37 12 38 6 30',PAPER,8),
    ('M44 8V23C44 39 68 39 68 23V8',PAPER,8),
    ('M83 8V34V19C83 3 107 3 107 19V34',PAPER,8),
    (disc(134,21,13.4)+'M147.4 21V34',PAPER,8),
    (disc(164,33,5),SUN,0)]
draw('wordmark',171,42,letters)
draw('wordmark_light',171,42,[(p,INK if c==PAPER else '#BE3B0D',w) for p,c,w in letters])

# Different fallback art lets an untagged collection still scan by medium.
draw('album_sleeve',240,240,[(disc(172,106,r), '#FFB48F' if r%3 else SUN, 2) for r in range(12,212,7)] +
     [(disc(172,106,54), SUN,0),(disc(172,106,8), INK,0)],bg='#462921')
draw('artist_sleeve',240,240,[(disc(120,87,48),'#D6DECB',0)] +
     [(f'M{x} 260 Q{x+24} 120 120 144 T{240-x} 260','#AEC9B8',4) for x in range(0,110,10)],bg='#1F3836')
draw('playlist_sleeve',240,240,[(f'M-10 {y+42} C 74 {y-100} 140 {y+100} 250 {y-42}', '#F6CFA6' if y<124 else '#C97356',3) for y in range(0,260,8)],bg='#48263C')
draw('empty',240,180,[(disc(140,90,70),'#423431',0)] +
    [(disc(140,90,r),'#8C6355',1.5) for r in range(32,66,6)] +
    [(disc(140,90,24),SUN,0),(disc(140,90,4),INK,0),('M20 47H140V167H20Z','#282321',0),
     ('M20 47H140V167H20Z','#BC8C76',2)] +
    [(f'M32 {y}C60 {y-40} 87 {y+28} 128 {y-13}',SUN,3) for y in (102,114,126)])
options = [
    [(disc(54,54,r),SUN,4) for r in (10,19,28)]+[(disc(54,54,4),PAPER,0)],
    [('M26 54H33L40 35L50 75L60 33L68 64L74 54H82','#AECEBC',5)],
    grooves]
for i,paths in enumerate(options,1):
    draw(f'concept_{i}',108,108,paths,False,INK)

# The printable 1024 x 500 store graphic keeps the name inside the crop-safe area.
feature = ['<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="500" viewBox="0 0 1024 500">',
    f'<rect width="1024" height="500" fill="{INK}"/>',
    f'<circle cx="763" cy="202" r="137" fill="{SUN}"/>',
    f'<path fill="{INK}" d="M400 300Q590 86 756 220T1050 140V510H400Z"/>']
for y in range(162,545,10):
    feature.append(f'<path fill="none" stroke="{SUN}" stroke-width="2" d="M440 {y+170}C720 {y-200} 774 {y+262} 1080 {y-52}"/>')
feature += ['<defs><linearGradient id="shade"><stop stop-color="#131210" offset="0.435"/><stop stop-color="#131210" stop-opacity="0" offset="0.64"/></linearGradient></defs>',
            '<rect fill="url(#shade)" width="1024" height="500"/>',
            '<g transform="translate(104 174) scale(2.2)">',
            *(BRAND/'wordmark.svg').read_text().splitlines()[1:-1], '</g>',
            f'<text x="111" y="332" fill="{PAPER}" font-family="Plus Jakarta Sans, sans-serif" font-size="34">Just listen.</text></svg>']
(BRAND/'feature.svg').write_text('\n'.join(feature)+'\n')

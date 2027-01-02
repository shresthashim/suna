"""Original 24-unit Suna UI glyphs. Generate an SVG contact sheet and Android vectors."""
from pathlib import Path
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
icons = {
    'home': 'M3 10L12 3L21 10V19Q21 21 19 21H15V15H9V21H5Q3 21 3 19Z',
    'search': 'M17 10.5A6.5 6.5 0 1 1 4 10.5A6.5 6.5 0 1 1 17 10.5M15.5 15.5L21 21',
    'library': 'M4 4V20M9 4V20M14 5L17 4L21 19L18 20Z',
    'lists': 'M3 6H17M3 11H13M3 16H10M20 8V17A3 3 0 1 1 17 14H20',
    'settings': 'M3 7H6M12 7H21M3 17H12M18 17H21M12 7A3 3 0 1 1 6 7A3 3 0 1 1 12 7M18 17A3 3 0 1 1 12 17A3 3 0 1 1 18 17',
    'history': 'M3.5 5V10H8.5M4 9A8.5 8.5 0 1 1 4 16M12 7V12L15 14',
    'heart': 'M12 20.5C9 18 2.5 13.5 2.5 8.5C2.5 3 9 2 12 6.5C15 2 21.5 3 21.5 8.5C21.5 13.5 15 18 12 20.5Z',
    'plus': 'M4 12H20M12 4V20',
    'close': 'M5 5L19 19M5 19L19 5',
    'tick': 'M4 12L9.5 17.5L20 6.5',
    'minus': 'M4 12H20',
    'back': 'M11 4L3 12L11 20M3 12H21',
    'down': 'M5 9L12 16L19 9',
    'up': 'M5 15L12 8L19 15',
    'right': 'M9 5L16 12L9 19',
    'queue': 'M3 5H21M3 11H13M3 17H11M16 11L22 15L16 19Z',
    'move': 'M4 9H20M4 15H20',
    'shuffle': 'M3 6H5C11 6 13 18 18 18H21M3 18H5Q7 18 9 15M15 8Q16 6 18 6H21M18 3L21 6L18 9M18 15L21 18L18 21',
    'repeat': 'M3 11V9Q3 6 6 6H20L17 3M20 6L17 9M21 13V15Q21 18 18 18H4L7 21M4 18L7 15',
    'one': 'M3 11V9Q3 6 6 6H20L17 3M20 6L17 9M21 13V15Q21 18 18 18H4L7 21M4 18L7 15M11 11L13 10V14',
    'headphones': 'M3 14V12A9 9 0 1 1 21 12V14M3 14H7V21H5Q3 21 3 19ZM21 14H17V21H19Q21 21 21 19Z',
    'video': 'M4 4H20Q22 4 22 6V18Q22 20 20 20H4Q2 20 2 18V6Q2 4 4 4ZM10 9L15 12L10 15Z',
    'music': 'M9 17V6L20 3V15M9 17A3.5 3 0 1 1 2 17A3.5 3 0 1 1 9 17M20 15A3.5 3 0 1 1 13 15A3.5 3 0 1 1 20 15',
    'eq': 'M3 10V14M7.5 6V18M12 3V21M16.5 8V16M21 5V19',
    'moon': 'M20.5 14A9 9 0 0 1 10 3.5A9 9 0 1 0 20.5 14Z',
    'lyrics': 'M5 3H19Q21 3 21 5V16Q21 18 19 18H10L5 22V18Q3 18 3 16V5Q3 3 5 3ZM8 8H16M8 13H14',
    'volume': 'M3 9H7L12 5V19L7 15H3ZM16 9Q19 12 16 15M19 6Q25 12 19 18',
    'device': 'M7 3H17Q19 3 19 5V19Q19 21 17 21H7Q5 21 5 19V5Q5 3 7 3ZM10 17H14',
    'bookmark': 'M6 4Q6 3 7 3H17Q18 3 18 4V21L12 17L6 21Z',
    'folder': 'M2 6Q2 4 4 4H9L12 7H20Q22 7 22 9V18Q22 20 20 20H4Q2 20 2 18ZM2 10H22',
    'info': 'M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12M12 11V16M12 7.5V7.7',
    'sort': 'M3 5H14M3 10H12M3 15H9M17 5V20L13 16M17 20L21 16',
    'grid': 'M3 3H10V10H3ZM14 3H21V10H14ZM3 14H10V21H3ZM14 14H21V21H14Z',
    'rows': 'M3 5H5M9 5H21M3 12H5M9 12H21M3 19H5M9 19H21',
    'refresh': 'M20 10A8 8 0 1 0 19 16M20 4V10H14',
    'expand': 'M3 9V3H9M15 3H21V9M3 15V21H9M21 15V21H15',
    'pip': 'M9 20H5Q3 20 3 18V6Q3 4 5 4H19Q21 4 21 6V10M12 13H22V20H12Z',
    'lock': 'M5 10H19V21H5ZM8 10V7A4 4 0 1 1 16 7V10M12 14V17',
    'unlock': 'M5 10H19V21H5ZM8 10V7A4 4 0 1 1 16 7M12 14V17',
    'ratio': 'M2 5H22V19H2ZM6 11V9H9M18 13V15H15',
    'rotate': 'M3 12A9 9 0 0 1 12 3M3 7V12H8M21 12A9 9 0 0 1 12 21M21 17V12H16M6 14L10 18L18 10L14 6Z',
    'stats': 'M5 19V12M12 19V4M19 19V8',
    'share': 'M12 15V3L7 8M12 3L17 8M4 13V20H20V13',
    'download': 'M12 3V15L7 10M12 15L17 10M4 15V20H20V15',
    'edit': 'M3 21L4 16L17 3L21 7L8 20ZM14 6L18 10',
    'remove': 'M3 6H21M9 6V3H15V6M6 6L7 21H17L18 6M10 10V17M14 10V17',
    'wave': 'M2 10C8 1 13 13 22 4M2 15C8 6 13 18 22 9M2 20C8 11 13 23 22 14',
    'globe': 'M21.5 12A9.5 9.5 0 1 1 2.5 12A9.5 9.5 0 1 1 21.5 12M2.5 12H21.5M12 2.5C6.5 6 6.5 18 12 21.5C17.5 18 17.5 6 12 2.5Z',
    'infinity': 'M12 12C9.8 9.1 8.4 7.5 6.5 7.5A4.5 4.5 0 0 0 6.5 16.5C10.2 16.5 13.8 7.5 17.5 7.5A4.5 4.5 0 0 1 17.5 16.5C15.6 16.5 14.2 14.9 12 12Z',
}
filled = {
    'liked': icons['heart'],
    'play': 'M6 4Q6 2 8 3L21 11Q22.5 12 21 13L8 21Q6 22 6 20Z',
    'pause': 'M5 4Q5 3 6 3H9Q10 3 10 4V20Q10 21 9 21H6Q5 21 5 20ZM14 4Q14 3 15 3H18Q19 3 19 4V20Q19 21 18 21H15Q14 21 14 20Z',
    'next': 'M4 5Q4 3 6 4L16 11Q17 12 16 13L6 20Q4 21 4 19ZM17 5Q17 4 18 4H19Q20 4 20 5V19Q20 20 19 20H18Q17 20 17 19Z',
    'previous': 'M20 5Q20 3 18 4L8 11Q7 12 8 13L18 20Q20 21 20 19ZM7 5Q7 4 6 4H5Q4 4 4 5V19Q4 20 5 20H6Q7 20 7 19Z',
    'more': ' '.join(f'M{x} 12a1.7 1.7 0 1 0 3.4 0a1.7 1.7 0 1 0 -3.4 0' for x in (3.3,10.3,17.3)),
}
sheet = ['<svg xmlns="http://www.w3.org/2000/svg" width="480" height="288" viewBox="0 0 480 288"><rect width="480" height="288" fill="#131210"/>']
for i, (key, path) in enumerate((icons | filled).items()):
    paint = 'android:fillColor="#FFFFFF"' if key in filled else 'android:strokeColor="#FFFFFF" android:strokeWidth="1.85" android:strokeLineCap="round" android:strokeLineJoin="round"'
    xml = f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">
    <path {paint}
        android:pathData="{path}" />
</vector>
'''
    ET.fromstring(xml)
    (ROOT/f'app/src/main/res/drawable/ic_{key}.xml').write_text(xml)
    brush = 'fill="#FFF7EA"' if key in filled else 'stroke="#FFF7EA" stroke-width="1.85" stroke-linecap="round" stroke-linejoin="round" fill="none"'
    sheet.append(f'<path id="{key}" transform="translate({12+(i%10)*48} {12+(i//10)*48})" {brush} d="{path}"/>')
(ROOT/'brand/glyphs.svg').write_text('\n'.join(sheet+['</svg>'])+'\n')

"""Draws the app icon from the logo in docs/screens. Needs fonttools.

Usage: python tools/make_icon.py > app/src/main/res/drawable/ic_launcher_foreground.xml
"""
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

font = instantiateVariableFont(TTFont("app/src/main/res/font/outfit.ttf"), {"wght": 600})
glyphs, cmap = font.getGlyphSet(), font.getBestCmap()
scale = 24 / font["head"].unitsPerEm


def text(x, y, value="Rp"):
    pen = SVGPathPen(glyphs, ntos=lambda n: f"{n:.1f}")
    for letter in value:
        glyph = glyphs[cmap[ord(letter)]]
        glyph.draw(TransformPen(pen, (scale, 0, 0, -scale, x, y)))
        x += glyph.width * scale
    return pen.getCommands()


INK = "#15171A"


def path(data, fill=None, stroke=INK, width=6):
    out = f'<path android:pathData="{data}"'
    if fill:
        out += f' android:fillColor="{fill}"'
    if stroke:
        out += (f' android:strokeColor="{stroke}" android:strokeWidth="{width}"'
                ' android:strokeLineCap="round" android:strokeLineJoin="round"')
    return out + " />"


def group(inner, **attrs):
    return "<group" + "".join(f' android:{k}="{v}"' for k, v in attrs.items()) + ">" + "".join(inner) + "</group>"


def oval(x, y, rx, ry):
    return f"M{x - rx},{y}a{rx},{ry} 0 1,0 {2 * rx},0a{rx},{ry} 0 1,0 {-2 * rx},0z"


hand = [
    path("M-10 1c-5-11-4-22 3-23 7 0 8 11 7 22", "#FFFFFF", width=4.6),
    path("M-23 8c0-12 12-12 24-9 12 2 20 0 27-7 6-4 11 2 8 8-6 13-20 21-37 21-13 0-22-4-22-13z", "#FFFFFF", width=4.6),
    path("M13 5c6 0 11-2 15-5M10 12c7 0 13-2 18-6", width=3),
]
hand = [group([group(hand, scaleX=1.3, scaleY=1.3)], rotation=-6)]
drawing = [
    path(oval(200, 302, 74, 7), "#2E000000", None),
    path("M172 214c-2 24-4 42-2 66M230 214c2 24 4 42 2 66", width=8),
    path("M174 274c-18-2-34 6-36 22h42c4-8 2-18-6-22zM228 274c18-2 34 6 36 22h-42c-4-8-2-18 6-22z", "#FFFFFF"),
    group([path("M96 158c-14 32-40 34-52 6", width=8),
           group([group(hand, scaleX=-1)], translateX=30, translateY=150)], rotation=16, pivotX=92, pivotY=160),
    group([path("M304 158c14 32 40 34 52 6", width=8),
           group(hand, translateX=370, translateY=150)], rotation=16, pivotX=308, pivotY=160),
    path("M84 88c40-16 76 12 116 0s76-16 116 0c5 44-5 88 0 132-40 14-76-10-116 0s-76 14-116 0c5-44-5-88 0-132z", "#E5383B"),
    path("M100 103c34-12 66 10 100 0s66-12 100 0c3 34-3 68 0 102-34 10-66-9-100 0s-66 10-100 0c3-34-3-68 0-102z",
         stroke="#FFD9D6", width=3),
    path(oval(200, 153, 52, 46), "#FFF3EA", width=5),
    path(text(108, 130), "#FFFFFF", None), path(text(264, 194), "#FFFFFF", None),
    path("M170 134l22 5M230 134l-22 5M172 148h18M210 148h18M180 171c10 12 30 12 42-3", width=5),
    path(oval(183, 152, 4, 4) + oval(221, 152, 4, 4), INK, None),
]
# The drawing is 460 x 320, starting at x = -30. Launchers show the middle 72 of 108.
SCALE = 70 / 460
print('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" '
      'android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">')
print(group(["\n".join(drawing)], scaleX=round(SCALE, 5), scaleY=round(SCALE, 5),
            translateX=round(54 - 200 * SCALE, 3), translateY=round(54 - 175 * SCALE, 3)))
print("</vector>")

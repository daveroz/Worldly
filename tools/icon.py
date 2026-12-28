"""Worldly's icon: its widgets, three tiles and the fourth turned, in sienna on the teal of the page, the lines of the hours
from the app's picture behind.

    python3 tools/icon.py [<file.png>]      writes the app's icons, or one 512 px picture of it (needs numpy, Pillow, shapely)

Placed on the adaptive icon's 108 dp grid, of which launchers show about the middle 72. The mark stands where the eye puts
its middle, not where its box does: the turned tile's points stick out but weigh little."""
import os
import sys

import numpy as np
from PIL import Image, ImageChops, ImageDraw
from shapely.affinity import rotate, scale, translate
from shapely.geometry import box
from shapely.ops import unary_union

DARK, LINE = '#0A1E1E', '#173231'
LIGHT = [(0, '#F4C79C'), (0.45, '#C9713F'), (1, '#55858C')]  # across the mark, from the upper right to the lower left
SIZE = 0.98


def rounded(l, t, r, b, c):
    return box(l + c, t + c, r - c, b - c).buffer(c, quad_segs=24)


def mark():
    """Four tiles, 22.25 wide and 4.5 apart, their corners as the app's; the upper right one turned, a little smaller."""
    a, b, c, d = 29.5, 51.75, 56.25, 78.5
    tiles = [rounded(a, a, b, b, 5.6), rounded(a, c, b, d, 5.6), rounded(c, c, d, d, 5.6)]
    x, y = (c + d) / 2, (a + b) / 2
    return unary_union([*tiles, rotate(rounded(x - 10.2, y - 10.2, x + 10.2, y + 10.2, 4.4), 45)])


def balanced(shape):
    """The mark at its size, its middle for the eye on the icon's: more than half way from its box's middle to its weight's,
    and half a dp lower, as its light top draws the eye up."""
    shape = scale(shape, SIZE, SIZE, origin=(54, 54))
    l, t, r, b = shape.bounds
    w = shape.centroid
    return translate(shape, 54 - (0.6 * w.x + 0.4 * (l + r) / 2), 54.5 - (0.6 * w.y + 0.4 * (t + b) / 2))


MARK = balanced(mark())
PARTS = list(MARK.geoms) if hasattr(MARK, 'geoms') else [MARK]


def ground(n, view):
    """The dark of the page, and the lines of the app's picture on it, thicker toward the bottom."""
    a, b = view
    y, x = np.mgrid[0:n, 0:n]
    x, y = a + (x + 0.5) / n * (b - a), a + (y + 0.5) / n * (b - a)
    u, v = (x - 18) / 72, (y - 18) / 72
    dx, dy = u - 1.08, v + 0.12                         # the pole, over the upper right corner
    r = np.hypot(dx, dy)
    hour = (np.arctan2(dy, -dx) + 0.34 * r) / (np.pi / 2) * 12
    wide, dot = np.clip(r * 0.75 - 0.2, 0, 1) * 2.7 + 0.15, (b - a) / n
    gy, gx = np.gradient(hour)
    off = np.abs(hour - np.round(hour)) / np.maximum(np.hypot(gx, gy), 1e-5)
    on = np.clip(wide / 2 / dot - off + 0.5, 0, 1)[..., None]
    rgb = lambda c: (np.array([int(c[i:i + 2], 16) for i in (1, 3, 5)]) / 255) ** 2.2
    img = (rgb(DARK) + (rgb(LINE) - rgb(DARK)) * on) ** (1 / 2.2)
    return Image.fromarray((img * 255 + 0.5).astype(np.uint8)).convert('RGBA')


def draw(px, mark=True, back=True, view=(0, 108), shape=None):
    n, (a, b) = px * 4, view
    k = n / (b - a)
    img = ground(n, view) if back else Image.new('RGBA', (n, n), (0, 0, 0, 0))
    if mark:
        on = Image.new('L', (n, n), 0)
        d = ImageDraw.Draw(on)
        for p in PARTS:
            d.polygon([((x - a) * k, (y - a) * k) for x, y in p.exterior.coords], fill=255)
            for h in p.interiors:
                d.polygon([((x - a) * k, (y - a) * k) for x, y in h.coords], fill=0)
        l, t, r, e = MARK.bounds
        y, x = np.mgrid[0:n, 0:n]
        x, y = a + (x + 0.5) / k, a + (y + 0.5) / k
        s = np.clip((r - x) / (r - l) * 0.38 + (y - t) / (e - t) * 0.62, 0, 1)
        lit = np.dstack([np.interp(s, [q for q, _ in LIGHT], [int(c[i:i + 2], 16) for _, c in LIGHT]) for i in (1, 3, 5)])
        img.paste(Image.fromarray((lit + 0.5).astype(np.uint8)), (0, 0), on)
        if not back:                                    # its colour runs on under the clear, so its edge stays clean
            img = Image.merge('RGBA', (*Image.fromarray((lit + 0.5).astype(np.uint8)).split(), on))
    if shape is not None:
        cut = Image.new('L', (n, n), 0)
        ImageDraw.Draw(cut).rounded_rectangle([0, 0, n - 1, n - 1], radius=shape * n, fill=255)
        img.putalpha(ImageChops.multiply(img.getchannel('A'), cut))
    return img.resize((px, px), Image.LANCZOS)


SHOWN = (18, 90)


def main():
    if len(sys.argv) > 1:
        return draw(512, view=SHOWN, shape=0.22).save(sys.argv[1])
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
    res = os.path.join(root, 'app/src/main/res')
    for dpi, k in (('mdpi', 1), ('hdpi', 1.5), ('xhdpi', 2), ('xxhdpi', 3), ('xxxhdpi', 4)):
        to = lambda name: os.path.join(res, f'mipmap-{dpi}', name + '.png')
        draw(round(108 * k), back=False).save(to('ic_launcher_foreground'))
        draw(round(108 * k), mark=False).convert('RGB').save(to('ic_launcher_background'))
        draw(round(48 * k), view=SHOWN, shape=0.22).save(to('ic_launcher'))
        draw(round(48 * k), view=SHOWN, shape=0.5).save(to('ic_launcher_round'))
    draw(1024).convert('RGB').save(os.path.join(root, 'assets/icon.png'), optimize=True)
    rings = [q.simplify(0.01) for p in PARTS for q in [p.exterior, *p.interiors]]
    path = ''.join('M' + 'L'.join(f'{x:.2f},{y:.2f}' for x, y in list(q.coords)[:-1]) + 'Z' for q in rings)
    with open(os.path.join(res, 'drawable/ic_launcher_monochrome.xml'), 'w') as f:
        f.write(f'''<?xml version="1.0" encoding="utf-8"?>
<!-- The themed icon's silhouette: the widgets, drawn by tools/icon.py -->
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" android:pathData="{path}" />
</vector>
''')


if __name__ == '__main__':
    main()

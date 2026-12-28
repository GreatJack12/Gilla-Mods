#!/usr/bin/env python3
"""Builds the Fr0gz Rooted art resources from the source images in art/.

Sources (art/*.webp, images made by Fr0gz):
  icon.webp    -> app/res/mipmap-*/ic_launcher.png (48..192 px, rounded tile, transparent corners)
                  app/res/drawable-nodpi/ic_app.webp (384 px, used in the app header)
  banner.webp  -> app/res/drawable-nodpi/banner.webp (hero banner, 1600x686)
  bg.webp      -> app/res/drawable-nodpi/bg.webp (background pattern, 900x1600)
  step1.webp, step2.webp, step3.webp, id.webp
               -> app/res/drawable-nodpi/ic_step1.webp, ic_step2.webp, ic_step3.webp, ic_id.webp
                  (cropped to the tile and rounded, 512 px)

Needs: Pillow (python -m pip install pillow)
Usage: python tools/make_art.py   (from the fr0gz-rooted folder)
"""
import os
from collections import Counter, deque
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, "art")
RES = os.path.join(ROOT, "app", "res")
NODPI = os.path.join(RES, "drawable-nodpi")
MIP = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}


def lum(p):
    return (p[0] * 299 + p[1] * 587 + p[2] * 114) // 1000


def near_white(p):
    return p[0] > 228 and p[1] > 228 and p[2] > 228


def diff(a, b):
    return abs(a[0] - b[0]) + abs(a[1] - b[1]) + abs(a[2] - b[2])


def tile_crop(im):
    """Crop a square tile image to the rounded tile: returns (cropped RGBA, corner radius)."""
    rgb = im.convert("RGB")
    w, h = rgb.size
    px = rgb.load()
    # 1. tile bounding box from strong brightness edges on the middle row / column
    xs = [x for x in range(1, w) if abs(lum(px[x, h // 2]) - lum(px[x - 1, h // 2])) > 8]
    ys = [y for y in range(1, h) if abs(lum(px[w // 2, y]) - lum(px[w // 2, y - 1])) > 8]
    if not xs or not ys:
        raise SystemExit("ERROR: no tile edge found")
    x0, x1 = xs[0], xs[-1] + 1
    y0, y1 = ys[0], ys[-1] + 1
    crop = rgb.crop((x0, y0, x1, y1))
    cw, ch = crop.size
    cp = crop.load()
    # 2. white paper around the rounded tile: flood-fill it from the corners with the tile background
    if min(cp[2, 2]) > 150:
        cnt = Counter(cp[x, y] for y in range(0, ch, 3) for x in range(0, cw, 3) if not near_white(cp[x, y]))
        tile_bg = cnt.most_common(1)[0][0]
        seen = bytearray(cw * ch)
        dq = deque()
        for sx, sy in ((0, 0), (cw - 1, 0), (0, ch - 1), (cw - 1, ch - 1)):
            if min(cp[sx, sy]) > 150:
                seen[sy * cw + sx] = 1
                dq.append((sx, sy))
        while dq:
            x, y = dq.popleft()
            cp[x, y] = tile_bg
            for nx, ny in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
                if 0 <= nx < cw and 0 <= ny < ch and not seen[ny * cw + nx] and min(cp[nx, ny]) > 150:
                    seen[ny * cw + nx] = 1
                    dq.append((nx, ny))
    # 3. corner radius: first pixel on the top edge that differs from the corner margin
    margin = cp[2, 2]
    r = next((x for x in range(cw) if diff(cp[x, 2], margin) > 18), cw // 6)
    return crop, max(r, 20)


def rounded(crop, radius, size):
    w, h = crop.size
    out = crop.convert("RGBA").resize((size, size), Image.LANCZOS)
    s = 4
    mask = Image.new("L", (size * s, size * s), 0)
    rad = max(1, round(radius * size / w) - 1) * s
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size * s - 1, size * s - 1), radius=rad, fill=255)
    out.putalpha(mask.resize((size, size), Image.LANCZOS))
    return out


def main():
    os.makedirs(NODPI, exist_ok=True)
    # banner + background: bytes copied as they are
    for name in ("banner.webp", "bg.webp"):
        with open(os.path.join(ART, name), "rb") as src, open(os.path.join(NODPI, name), "wb") as dst:
            dst.write(src.read())
        print("copied", name)

    # launcher icon + in-app icon
    icon = Image.open(os.path.join(ART, "icon.webp"))
    crop, r = tile_crop(icon)
    print("icon tile", crop.size, "corner radius", r)
    for name, size in MIP.items():
        d = os.path.join(RES, "mipmap-" + name)
        os.makedirs(d, exist_ok=True)
        rounded(crop, r, size).save(os.path.join(d, "ic_launcher.png"), optimize=True)
    rounded(crop, r, 384).save(os.path.join(NODPI, "ic_app.webp"), quality=92, method=6)
    print("icon -> mipmaps + ic_app.webp")

    # step icons + identity icon
    for src, dst in (("step1.webp", "ic_step1.webp"), ("step2.webp", "ic_step2.webp"),
                     ("step3.webp", "ic_step3.webp"), ("id.webp", "ic_id.webp")):
        im = Image.open(os.path.join(ART, src))
        crop, r = tile_crop(im)
        print(src, "tile", crop.size, "corner radius", r)
        rounded(crop, r, 512).save(os.path.join(NODPI, dst), quality=92, method=6)
        print("  ->", dst)


if __name__ == "__main__":
    main()

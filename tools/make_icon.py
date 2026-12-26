#!/usr/bin/env python3
"""黒猫小説リーダー アイコン生成: 黒猫 + 開いた本（縦書きの列）"""
from PIL import Image, ImageDraw
import os

BASE = os.path.join(os.path.dirname(__file__), "..", "res")
CREAM = (247, 242, 231, 255)
BLACK = (20, 20, 20, 255)
WHITE = (255, 255, 255, 255)
RED = (200, 40, 40, 255)
GRAY = (90, 90, 90, 255)


def draw_motif(d, s):
    """s = canvas size. Motif centered, within adaptive-icon safe zone."""
    cx = s / 2
    # --- cat ears ---
    ear_w, ear_h = s * 0.13, s * 0.16
    head_r = s * 0.185
    head_cy = s * 0.36
    for sign in (-1, 1):
        ex = cx + sign * head_r * 0.72
        d.polygon([(ex - ear_w / 2, head_cy - head_r * 0.55),
                   (ex + ear_w / 2, head_cy - head_r * 0.55),
                   (ex + sign * ear_w * 0.1, head_cy - head_r * 0.55 - ear_h)],
                  fill=BLACK)
    # --- cat head ---
    d.ellipse([cx - head_r, head_cy - head_r, cx + head_r, head_cy + head_r], fill=BLACK)
    # eyes
    er = s * 0.022
    for sign in (-1, 1):
        ex = cx + sign * head_r * 0.38
        ey = head_cy - head_r * 0.08
        d.ellipse([ex - er, ey - er * 1.5, ex + er, ey + er * 1.5], fill=WHITE)
    # nose / mouth
    ny = head_cy + head_r * 0.34
    d.polygon([(cx - s * 0.018, ny), (cx + s * 0.018, ny), (cx, ny + s * 0.02)], fill=RED)
    # red collar
    collar_y = head_cy + head_r * 0.92
    d.rounded_rectangle([cx - head_r * 0.78, collar_y, cx + head_r * 0.78, collar_y + s * 0.045],
                        radius=min(s * 0.02, s * 0.045 / 2 - 1), fill=RED)
    # bell
    br = s * 0.028
    by = collar_y + s * 0.045
    d.ellipse([cx - br, by - br * 0.4, cx + br, by + br * 1.6], fill=(240, 190, 60, 255),
              outline=BLACK, width=max(1, int(s * 0.006)))

    # --- open book ---
    book_top = s * 0.585
    book_bot = s * 0.87
    book_half = s * 0.305
    spine_dip = s * 0.035
    # cover (black, slightly larger)
    d.polygon([(cx - book_half, book_top), (cx, book_top + spine_dip),
               (cx + book_half, book_top), (cx + book_half, book_bot),
               (cx, book_bot - spine_dip), (cx - book_half, book_bot)], fill=BLACK)
    # pages (white, inset)
    inset = s * 0.028
    d.polygon([(cx - book_half + inset, book_top + inset * 0.7),
               (cx, book_top + spine_dip + inset * 0.7),
               (cx + book_half - inset, book_top + inset * 0.7),
               (cx + book_half - inset, book_bot - inset * 0.7),
               (cx, book_bot - spine_dip - inset * 0.7),
               (cx - book_half + inset, book_bot - inset * 0.7)], fill=WHITE)
    # spine line
    d.line([(cx, book_top + spine_dip), (cx, book_bot - spine_dip)],
           fill=GRAY, width=max(1, int(s * 0.008)))
    # vertical text columns (right page denser = reading direction)
    col_w = max(2, int(s * 0.014))
    for i in range(3):
        x = cx + s * (0.075 + i * 0.085)
        d.line([(x, book_top + s * 0.055), (x, book_bot - s * 0.055)], fill=BLACK, width=col_w)
    for i in range(3):
        x = cx - s * (0.075 + i * 0.085)
        d.line([(x, book_top + s * 0.055), (x, book_bot - s * 0.055)], fill=GRAY, width=col_w)


def make(size, path, background=True, rounded=False):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if background:
        if rounded:
            d.rounded_rectangle([0, 0, size - 1, size - 1], radius=size * 0.18, fill=CREAM)
        else:
            d.rectangle([0, 0, size, size], fill=CREAM)
    draw_motif(d, size)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    print(path, size)


# legacy launcher icons
for folder, size in [("mipmap-mdpi", 48), ("mipmap-hdpi", 72), ("mipmap-xhdpi", 96),
                     ("mipmap-xxhdpi", 144), ("mipmap-xxxhdpi", 192)]:
    make(size, os.path.join(BASE, folder, "ic_launcher.png"), rounded=True)
# adaptive icon foreground (432, transparent, motif in safe zone via padding)
fg = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
inner = Image.new("RGBA", (300, 300), (0, 0, 0, 0))
draw_motif(ImageDraw.Draw(inner), 300)
fg.paste(inner, (66, 66), inner)
os.makedirs(os.path.join(BASE, "mipmap-xxxhdpi"), exist_ok=True)
fg.save(os.path.join(BASE, "mipmap-xxxhdpi", "ic_launcher_foreground.png"))
print("foreground 432")
# preview for the user
make(512, os.path.join(os.path.dirname(__file__), "..", "icon-preview.png"), rounded=True)

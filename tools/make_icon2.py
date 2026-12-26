#!/usr/bin/env python3
"""生成画像からアイコン一式を作る（かわいい黒猫版）"""
from PIL import Image, ImageDraw
import os, glob
HERE = os.path.dirname(__file__)
SRC = sorted(glob.glob(os.path.join(HERE, "media-generation-kuroneko-icon-*.webp")))[-1]
BASE = os.path.join(HERE, "..", "res")
CREAM = (247, 242, 231, 255)
src = Image.open(SRC).convert("RGBA")
w, h = src.size
s = min(w, h)
src = src.crop(((w-s)//2, (h-s)//2, (w+s)//2, (h+s)//2))

def rounded(img, radius_ratio=0.18):
    size = img.size[0]
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0,0,size-1,size-1], radius=size*radius_ratio, fill=255)
    out = Image.new("RGBA", (size,size), (0,0,0,0))
    out.paste(img, (0,0), mask)
    return out

for folder, size in [("mipmap-mdpi",48),("mipmap-hdpi",72),("mipmap-xhdpi",96),
                     ("mipmap-xxhdpi",144),("mipmap-xxxhdpi",192)]:
    p = os.path.join(BASE, folder, "ic_launcher.png")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    rounded(src.resize((size,size), Image.LANCZOS)).save(p)
    print(p, size)
# adaptive foreground: motif scaled into safe zone over cream
fg = Image.new("RGBA", (432,432), CREAM)
inner = src.resize((340,340), Image.LANCZOS)
fg.paste(inner, (46,46))
fg.save(os.path.join(BASE, "mipmap-xxxhdpi", "ic_launcher_foreground.png"))
rounded(src.resize((512,512), Image.LANCZOS)).save(os.path.join(HERE, "..", "icon-preview.png"))
print("done", SRC)

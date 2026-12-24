"""Turn a picked candidate into an app-ready picture: python finish.py <png> <out.webp> [size] [--keep-pale] [--hole=x,y ...].

Removes the plain background connected to the image border, un-mixes its colour from the anti-aliased edge, trims, pads to a square
and saves a transparent WebP. Needs Pillow and numpy (both in ComfyUI's python_embeded).
"""
import sys

import numpy as np
from PIL import Image

# --keep-pale: for grey or white subjects on white (cat, grey hair, tap); also keeps the ground shadow.
keep_pale = "--keep-pale" in sys.argv
# --hole=x,y: a point (source pixels) in background enclosed by the subject, e.g. between a dog's legs.
holes = [tuple(map(int, a[7:].split(","))) for a in sys.argv if a.startswith("--hole=")]
args = [a for a in sys.argv[1:] if not a.startswith("--")]
src, dst = args[0], args[1]
size = int(args[2]) if len(args) > 2 else 512

rgb = np.asarray(Image.open(src).convert("RGB")).astype(np.float32) / 255
frame = np.concatenate([rgb[:8].reshape(-1, 3), rgb[-8:].reshape(-1, 3), rgb[:, :8].reshape(-1, 3), rgb[:, -8:].reshape(-1, 3)])
back = np.median(frame, 0)
dist = np.abs(rgb - back).max(2)
if back.min() > 0.93 and not keep_pale:  # white: also drop the pale, unsaturated ground shadow FLUX likes to add (never bluish)
    mx, mn = rgb.max(2), rgb.min(2)
    bg_like = (mx > 0.72) & ((mx - mn) / np.maximum(mx, 1e-6) < 0.16) & (rgb[..., 2] <= rgb[..., 0] + 0.02)
    bg_like |= dist < 0.05  # the background itself may be slightly bluish
else:  # only pixels that match the background colour
    bg_like = dist < (0.03 if keep_pale else 0.07)
    if not keep_pale:  # a ground shadow is the same background colour, only darker
        ratio = rgb / back
        bg_like |= (ratio.max(2) - ratio.min(2) < 0.09) & (ratio.mean(2) > 0.55) & (ratio.mean(2) < 1)

# Flood fill from the border (and the given holes) through background-like pixels only.
bg = np.zeros_like(bg_like)
bg[0, :], bg[-1, :], bg[:, 0], bg[:, -1] = bg_like[0, :], bg_like[-1, :], bg_like[:, 0], bg_like[:, -1]
for x, y in holes:
    if not bg_like[y, x]:
        sys.exit(f"--hole={x},{y} is not background")
    bg[y, x] = True
while True:
    grown = bg.copy()
    grown[1:, :] |= bg[:-1, :]
    grown[:-1, :] |= bg[1:, :]
    grown[:, 1:] |= bg[:, :-1]
    grown[:, :-1] |= bg[:, 1:]
    grown &= bg_like
    if (grown == bg).all():
        break
    bg = grown

alpha = (~bg).astype(np.float32)
# Edge pixels next to the background are part background: estimate their coverage and remove its colour.
near = bg.copy()
for _ in range(3):
    near = near | np.roll(near, 1, 0) | np.roll(near, -1, 0) | np.roll(near, 1, 1) | np.roll(near, -1, 1)
edge = near & ~bg
cover = np.clip(dist / 0.35, 0, 1)
alpha[edge] = cover[edge]
a = np.maximum(alpha, 1e-3)[..., None]
fg = np.clip((rgb - (1 - a) * back) / a, 0, 1)

rgba = np.dstack([fg, alpha])
img = Image.fromarray((rgba * 255).astype(np.uint8), "RGBA")
img = img.crop(img.getbbox())
side = int(max(img.size) * 1.08)
canvas = Image.new("RGBA", (side, side), (0, 0, 0, 0))
canvas.paste(img, ((side - img.width) // 2, (side - img.height) // 2))
canvas.resize((size, size), Image.LANCZOS).save(dst, "WEBP", quality=90, method=6)
print(dst)

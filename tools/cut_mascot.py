# usage: python tools/cut_mascot.py docs/brand/pip_character_sheet.png app/src/main/res/drawable-nodpi
import sys, numpy as np
from PIL import Image
import os
src, out = sys.argv[1], sys.argv[2]
prev = sys.argv[3] if len(sys.argv) > 3 else 'build/mascot_preview'  # never inside res/
os.makedirs(prev, exist_ok=True)
im = np.asarray(Image.open(src).convert('RGB')).astype(np.float32)
R,G,B = im[...,0], im[...,1], im[...,2]
green = G - np.maximum(R, B)                     # how "chroma green" a pixel is
alpha = 1 - np.clip((green - 70) / (150 - 70), 0, 1)
# despill: pull green down on remaining pixels so edges don't glow green
mx = np.maximum(R, B)
spill = np.clip(green - 25, 0, None) * (alpha < 1)  # only edge pixels
G2 = np.where(alpha < 0.999, np.minimum(G, mx + 25), G)
rgba = np.dstack([R, G2, B, alpha * 255]).clip(0,255).astype(np.uint8)
names = ['happy','cheer','dizzy','sad','calm','think']
H, W = rgba.shape[:2]; cw, ch = W // 3, H // 2
cells = [rgba[r*ch:(r+1)*ch, c*cw:(c+1)*cw] for r in range(2) for c in range(3)]
# union bbox (relative to cell) so every mood shares scale + anchor
x0=y0=10**9; x1=y1=0
for cell in cells:
    a = cell[...,3] > 20
    ys, xs = np.where(a)
    x0=min(x0,xs.min()); x1=max(x1,xs.max()); y0=min(y0,ys.min()); y1=max(y1,ys.max())
side = max(x1-x0, y1-y0) + 24
cx, cy = (x0+x1)//2, (y0+y1)//2
for n, cell in zip(names, cells):
    canvas = Image.new('RGBA', (side, side), (0,0,0,0))
    img = Image.fromarray(cell, 'RGBA')
    canvas.paste(img, (side//2 - cx, side//2 - cy))
    canvas = canvas.resize((480, 480), Image.LANCZOS)
    canvas.save(f'{out}/pip_{n}.webp', 'WEBP', lossless=False, quality=92, method=6)
    canvas.save(f'{prev}/_preview_{n}.png')
# face crop for the floating bubble (from happy): upper body, square
happy = Image.open(f'{prev}/_preview_happy.png')
w = happy.width
face = happy.crop((int(w*0.17), int(w*0.10), int(w*0.83), int(w*0.76))).resize((256,256), Image.LANCZOS)
face.save(f'{out}/pip_face.webp', 'WEBP', quality=92, method=6)
dz = Image.open(f'{prev}/_preview_dizzy.png').crop((int(w*0.17), int(w*0.10), int(w*0.83), int(w*0.76))).resize((256,256), Image.LANCZOS)
dz.save(f'{out}/pip_face_dizzy.webp', 'WEBP', quality=92, method=6)
print('side', side, 'bbox', x0,y0,x1,y1)

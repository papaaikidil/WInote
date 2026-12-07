#!/usr/bin/env python3
"""
Goresan "tulisan tangan" contoh dari sebuah teks: huruf dicetak dengan font (PIL + raqm, huruf Arab tersambung),
lalu kerangka tiap bagian huruf ditelusuri jadi garis pena. Urutan menulis mengikuti arah tulisannya: teks Arab dari
kanan ke kiri (badan kata dulu, lalu titik dan harakat), teks Latin dari kiri ke kanan.
Pemakaian: tulis-arab.py "<teks>" <x_kanan_atau_kiri> <y_atas> <tinggi_huruf_pt> keluaran.json [gambar.png]
Hasil: JSON [[x,y,x,y,…],…] dalam poin halaman.
"""
import json
import sys
from collections import deque

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from skimage.measure import label
from skimage.morphology import skeletonize

text, anchor_x, top, size_pt, out = sys.argv[1], float(sys.argv[2]), float(sys.argv[3]), float(sys.argv[4]), sys.argv[5]
png = sys.argv[6] if len(sys.argv) > 6 else None
rtl = any('\u0600' <= c <= '\u06ff' for c in text)

PX = 140
font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", PX)
w = int(font.getlength(text, direction="rtl" if rtl else "ltr", features=None)) + 80
img = Image.new("L", (w, PX * 2), 0)
d = ImageDraw.Draw(img)
d.text((40, PX // 3), text, fill=255, font=font, direction="rtl" if rtl else "ltr")
a = np.array(img) > 128
lab = label(a, connectivity=2)
n = lab.max()

NB = [(-1, -1), (-1, 0), (-1, 1), (0, -1), (0, 1), (1, -1), (1, 0), (1, 1)]


def trace(mask):
    """Kerangka satu bagian huruf → beberapa garis (yang terpanjang dulu)."""
    sk = skeletonize(mask)
    pts = set(zip(*np.nonzero(sk)))
    if not pts:
        ys, xs = np.nonzero(mask)
        return [[(int(ys.mean()), int(xs.mean()))]]
    lines = []
    while pts:
        def nbrs(p):
            return [(p[0] + dy, p[1] + dx) for dy, dx in NB if (p[0] + dy, p[1] + dx) in pts]

        def bfs(start):
            prev = {start: None}
            q = deque([start])
            last = start
            while q:
                p = q.popleft()
                last = p
                for nb in nbrs(p):
                    if nb not in prev:
                        prev[nb] = p
                        q.append(nb)
            return last, prev

        ends = [p for p in pts if len(nbrs(p)) <= 1] or list(pts)
        # Mulai dari ujung yang paling kanan (Arab) atau paling kiri (Latin).
        # Ujung yang jauh dari sisi itu (huruf bergelang seperti م) diganti titik kerangka yang paling pinggir.
        span = max(p[1] for p in pts) - min(p[1] for p in pts)
        if rtl:
            start = max(ends, key=lambda p: p[1])
            edge = max(pts, key=lambda p: p[1])
            if edge[1] - start[1] > span * 0.15:
                start = edge
        else:
            start = min(ends, key=lambda p: p[1])
            edge = min(pts, key=lambda p: p[1])
            if start[1] - edge[1] > span * 0.15:
                start = edge
        far, prev = bfs(start)
        path = []
        p = far
        while p is not None:
            path.append(p)
            p = prev[p]
        path.reverse()
        for p in path:
            pts.discard(p)
        # Cabang yang cukup panjang jadi goresan sendiri; sisa yang kecil dibuang.
        if len(path) >= 6 or not lines:
            lines.append(path)
        if len(lines) >= 4 or len(pts) < 10:
            break
    return lines


parts = []
for k in range(1, n + 1):
    m = lab == k
    ys, xs = np.nonzero(m)
    parts.append(dict(mask=m, left=xs.min(), right=xs.max(), top=ys.min(), bottom=ys.max(), area=len(xs)))
big_area = max(p["area"] for p in parts)
bodies = [p for p in parts if p["area"] >= big_area * 0.12]
small = [p for p in parts if p["area"] < big_area * 0.12]
bodies.sort(key=lambda p: -p["right"] if rtl else p["left"])
order = []
for b in bodies:
    order.append(b)
    # Titik dan harakat milik badan huruf ini: yang tengahnya ada di atas/bawah badan ini.
    mine = [s for s in small if b["left"] - 6 <= (s["left"] + s["right"]) / 2 <= b["right"] + 6]
    mine.sort(key=lambda s: -s["right"] if rtl else s["left"])
    ids = {id(s) for s in mine}
    small = [s for s in small if id(s) not in ids]
    order += mine
order += small

scale = size_pt / PX
ink_left = min(p["left"] for p in parts)
ink_right = max(p["right"] for p in parts)
ink_top = min(p["top"] for p in parts)
strokes = []
for p in order:
    for path in trace(p["mask"]):
        pts = path[::3] + ([path[-1]] if len(path) % 3 != 1 else [])
        flat = []
        for (y, x) in pts:
            px = (anchor_x - (ink_right - x) * scale) if rtl else (anchor_x + (x - ink_left) * scale)
            flat += [round(px, 2), round(top + (y - ink_top) * scale, 2)]
        if len(flat) == 2:
            flat += [flat[0] + 0.5, flat[1] + 0.5]
        strokes.append(flat)
json.dump(strokes, open(out, "w"))

if png:
    W = int(max(max(s[0::2]) for s in strokes) + 40)
    H = int(max(max(s[1::2]) for s in strokes) + 40)
    im = Image.new("RGB", (W * 2, H * 2), "white")
    dd = ImageDraw.Draw(im)
    for i, s in enumerate(strokes):
        xy = [(s[j] * 2, s[j + 1] * 2) for j in range(0, len(s), 2)]
        col = (int(255 * i / max(1, len(strokes) - 1)), 0, 255 - int(255 * i / max(1, len(strokes) - 1)))
        dd.line(xy, fill=col, width=3)
        dd.ellipse([xy[0][0] - 4, xy[0][1] - 4, xy[0][0] + 4, xy[0][1] + 4], fill=(0, 160, 0))
    im.save(png)
print(len(strokes), "goresan")

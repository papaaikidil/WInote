#!/usr/bin/env python3
"""Goresan satu jari dari berkas JSON (titik dalam persen layar 2560x1800) menjadi skrip sendevent di folder g/.
Pemakaian: tulis-panduan.py <perangkat> <maxX> <maxY> <W> <H> <json> <kunci> [kunci...]"""
import os, sys, json, struct, math
dev, maxx, maxy, W, H = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4]), int(sys.argv[5])
S = json.load(open(sys.argv[6]))
os.makedirs("g", exist_ok=True)
for f in os.listdir("g"):
    os.remove(os.path.join("g", f))
out, frame = [], []
def ev(t, c, v): frame.append(struct.pack("<qqHHi", 0, 0, t, c, v))
def sx(px): return int(px * maxx / max(1, W - 1))
def sy(py): return int(py * maxy / max(1, H - 1))
def syn():
    ev(0, 0, 0)
    name = f"{len(out):05d}.bin"
    with open(os.path.join("g", name), "wb") as f: f.write(b"".join(frame))
    frame.clear(); out.append(f"cat /data/local/tmp/g/{name} > {dev}")
tid = 700
for key in sys.argv[7:]:
    for st in S[key]:
        P = [(W * x / 100, H * y / 100) for x, y in st]
        pts = [P[0]]
        for a, b in zip(P, P[1:]):
            n = max(1, int(math.hypot(b[0] - a[0], b[1] - a[1]) / 9))
            pts += [(a[0] + (b[0] - a[0]) * i / n, a[1] + (b[1] - a[1]) * i / n) for i in range(1, n + 1)]
        tid += 1
        ev(3, 47, 0); ev(3, 57, tid); ev(3, 53, sx(pts[0][0])); ev(3, 54, sy(pts[0][1])); ev(3, 58, 600); ev(1, 330, 1); syn()
        for x, y in pts[1:]:
            ev(3, 47, 0); ev(3, 53, sx(x)); ev(3, 54, sy(y)); syn()
        ev(3, 47, 0); ev(3, 57, -1); ev(1, 330, 0); syn()
        out.append("usleep 60000")
with open(os.path.join("g", "run.sh"), "w") as f: f.write("\n".join(out) + "\n")

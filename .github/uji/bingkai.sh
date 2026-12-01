#!/usr/bin/env bash
# Bingkai foto: sisipkan bingkai dari pemilih, seret gambar ke dalam bingkai, atur letak foto, tepi pudar,
# ganti bentuk, urungkan, polaroid, keluarkan gambar, ekspor PDF, dan buka ulang catatan.
set -x
PKG=id.hananote.app
OUT=uji-hasil
mkdir -p $OUT
adb install -r app/build/outputs/apk/debug/app-debug.apk || { echo "PASANG GAGAL"; exit 1; }
sleep 30
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1
adb shell settings put global hide_error_dialogs 1
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 0
sleep 5
adb logcat -c
SIZE=$(adb shell wm size | tail -1 | sed 's/.*: //' | tr -d '\r')
W=${SIZE%x*}; H=${SIZE#*x}
DEN=$(adb shell wm density | tail -1 | sed 's/.*: //' | tr -d '\r')
echo "layar $W x $H, density $DEN" | tee $OUT/layar.txt
dp() { echo $(( $1 * DEN / 160 )); }
n=0
lihat() {
  n=$((n+1)); local nm="$OUT/$(printf %02d $n)-$1"
  adb exec-out screencap -p > "$nm.png"
  adb shell uiautomator dump /sdcard/ui.xml >> "$OUT/dump-log.txt" 2>&1
  adb pull /sdcard/ui.xml "$nm.xml" >/dev/null 2>&1
}
shot() { n=$((n+1)); adb exec-out screencap -p > "$OUT/$(printf %02d $n)-$1.png"; }
find_bounds() {
  adb shell uiautomator dump /sdcard/ui.xml >> "$OUT/dump-log.txt" 2>&1
  adb pull /sdcard/ui.xml "$OUT/ui-last.xml" >/dev/null 2>&1
  python3 - "$1" "$OUT/ui-last.xml" <<'PY'
import re, sys, html
want, path = sys.argv[1], sys.argv[2]
xml = open(path, encoding='utf-8', errors='ignore').read()
for m in re.finditer(r'<node [^>]*>', xml):
    n = m.group(0)
    t = re.search(r' text="([^"]*)"', n); d = re.search(r'content-desc="([^"]*)"', n)
    if (t and html.unescape(t.group(1)) == want) or (d and html.unescape(d.group(1)) == want):
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if b:
            print(*map(int, b.groups()))
            break
PY
}
find_node() {
  local b; b=$(find_bounds "$1")
  [ -z "$b" ] && return 0
  set -- $b
  echo $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}
tap_node() {
  local p; p=$(find_node "$1")
  if [ -z "$p" ]; then echo "TIDAK KETEMU: $1" | tee -a $OUT/hilang.txt; return 1; fi
  adb shell input tap $p; sleep ${2:-2}
}
balik() { adb shell input keyevent 4; sleep ${1:-2}; }
for k in $(seq 1 60); do adb shell service check activity 2>/dev/null | grep -q "found" && break; sleep 3; done
python3 -m pip install --quiet --break-system-packages pillow >/dev/null 2>&1 || python3 -m pip install --quiet pillow >/dev/null 2>&1

baca() { adb shell "run-as $PKG cat files/$1" < /dev/null 2>/dev/null; }
taruh() { adb push "$1" /data/local/tmp/$2 >/dev/null; adb shell "run-as $PKG cp /data/local/tmp/$2 files/$2" < /dev/null; }
idbaru() { baca hana/notes.json | python3 -c "import json,sys; a=sorted(json.load(sys.stdin), key=lambda n: -n['created']); print(a[$1]['id'])"; }
sisip_gambar() { adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_gambar $1" >/dev/null 2>&1; sleep ${2:-5}; }

# Foto contoh: pemandangan (mendatar) dan bunga (tegak).
python3 - <<'PY'
from PIL import Image, ImageDraw
w, h = 1500, 1000
im = Image.new('RGB', (w, h)); d = ImageDraw.Draw(im)
for y in range(h):
    t = y / h
    d.line([(0, y), (w, y)], fill=(int(70 + 180 * t), int(140 + 70 * t), int(230 - 80 * t)))
d.ellipse([1000, 170, 1220, 390], fill=(255, 214, 102))
d.polygon([(0, 700), (380, 420), (760, 690), (1100, 470), (1500, 720), (1500, 1000), (0, 1000)], fill=(70, 150, 90))
d.polygon([(0, 860), (500, 720), (1500, 880), (1500, 1000), (0, 1000)], fill=(40, 110, 70))
d.rectangle([560, 610, 760, 780], fill=(200, 60, 50)); d.polygon([(540, 620), (660, 520), (780, 620)], fill=(120, 40, 40))
im.save('/tmp/foto1.png')
w, h = 1000, 1300
im = Image.new('RGB', (w, h), (250, 236, 200)); d = ImageDraw.Draw(im)
for i, c in enumerate([(236, 80, 120), (250, 150, 60), (120, 90, 200), (60, 170, 160)]):
    cx, cy = 260 + (i % 2) * 480, 330 + (i // 2) * 600
    for k in range(8):
        import math
        a = k * math.pi / 4
        px, py = cx + 130 * math.cos(a), cy + 130 * math.sin(a)
        d.ellipse([px - 90, py - 90, px + 90, py + 90], fill=c)
    d.ellipse([cx - 80, cy - 80, cx + 80, cy + 80], fill=(255, 220, 90))
im.save('/tmp/foto2.png')
PY
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 8
taruh /tmp/foto1.png foto1.png
taruh /tmp/foto2.png foto2.png

# Kotak abu-abu bingkai kosong (#E3E7EF) di layar: kiri atas kanan bawah.
kotak_kosong() {
  adb exec-out screencap -p > /tmp/k.png
  python3 - <<'PY'
from PIL import Image
im = Image.open('/tmp/k.png').convert('RGB'); W, H = im.size; px = im.load()
xs, ys = [], []
for y in range(int(H * 0.25), int(H * 0.97), 3):
    for x in range(int(W * 0.15), W, 3):
        r, g, b = px[x, y]
        if abs(r - 227) <= 2 and abs(g - 231) <= 2 and abs(b - 239) <= 2:
            xs.append(x); ys.append(y)
if len(xs) > 200:
    xs.sort(); ys.sort()
    k = len(xs) // 100
    print(xs[k], ys[k], xs[-1 - k], ys[-1 - k], len(xs))
else:
    print(0, 0, 0, 0, len(xs))
PY
}
seret() { # x0 y0 x1 y1 [potret-tengah]
  local x0=$1 y0=$2 x1=$3 y1=$4
  adb shell input motionevent DOWN $x0 $y0
  for k in 1 2 3 4 5 6 7 8 9 10; do adb shell input motionevent MOVE $(( x0 + (x1 - x0) * k / 10 )) $(( y0 + (y1 - y0) * k / 10 )); done
  sleep 1
  [ -n "$5" ] && shot "$5"
  adb shell input motionevent UP $x1 $y1
  sleep 2
}
buka_bingkai() {
  find_node "Bingkai" | grep -q . || tap_node "Sisipkan" 2 || true
  tap_node "Bingkai" 3
}
pilih_bingkai() {
  tap_node "$1" 3 && return 0
  # Belum terlihat: gulir isi dialog.
  adb shell input swipe $((W / 2)) $((H * 70 / 100)) $((W / 2)) $((H * 30 / 100)) 400; sleep 2
  tap_node "$1" 3
}

# ---------- 1. Catatan baru, pemilih bingkai ----------
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 8
NID=$(idbaru 0)
echo "catatan: $NID" | tee -a $OUT/hasil.txt
lihat catatan-baru
buka_bingkai
lihat pemilih-bingkai
# ---------- 2. Bingkai hati, digeser ke kiri ----------
pilih_bingkai "Hati"
lihat hati-kosong
read A0 B0 A1 B1 NA < <(kotak_kosong)
echo "hati kosong: $A0 $B0 $A1 $B1 ($NA titik)" | tee -a $OUT/hasil.txt
MX=$(( (A0 + A1) / 2 )); MY=$(( (B0 + B1) / 2 ))
seret $MX $MY $(( MX - W * 15 / 100 )) $MY
read A0 B0 A1 B1 NA < <(kotak_kosong)
HX=$(( (A0 + A1) / 2 )); HY=$(( (B0 + B1) / 2 ))
echo "hati digeser: $A0 $B0 $A1 $B1 → tengah $HX $HY" | tee -a $OUT/hasil.txt
# Lepas pilihan lewat tombol centang di bilah pilihan.
tap_node "Selesai" 2
lihat hati-di-kiri
# ---------- 3. Gambar lepas diseret masuk ke bingkai hati ----------
sisip_gambar foto2.png 6
lihat gambar-lepas
seret $MX $MY $HX $HY sedang-diseret-di-atas-bingkai
lihat sesudah-dilepas
read A0 B0 A1 B1 NB < <(kotak_kosong)
echo "abu-abu bingkai kosong sesudah dilepas: $NB titik (sebelumnya $NA)" | tee -a $OUT/hasil.txt
# ---------- 4. Atur gambar di dalam bingkai ----------
tap_node "Atur gambar" 3 && lihat atur-gambar
seret $HX $HY $(( HX + $(dp 90) )) $(( HY + $(dp 40) )) sedang-mengatur
lihat sesudah-diatur
tap_node "Selesai" 2 || true
lihat selesai-atur
# ---------- 5. Tepi pudar dan bentuk ----------
tap_node "Tepi pudar" 2 && lihat menu-pudar
tap_node "Banyak" 3
lihat hati-pudar
tap_node "Bentuk" 3 && lihat dialog-bentuk
pilih_bingkai "Bunga"
lihat jadi-bunga
tap_node "Urungkan" 3
lihat urungkan-bentuk
# Bingkai yang diputar tetap bisa diatur.
tap_node "Pilih" 2
adb shell input tap $HX $HY; sleep 2
tap_node "Putar" 2 && lihat hati-diputar
tap_node "Atur gambar" 3 && seret $HX $HY $(( HX - $(dp 60) )) $HY diputar-sedang-diatur
tap_node "Selesai" 2 || true
# ---------- 6. Bingkai pudar oval diisi langsung (bingkai kosong terpilih) ----------
tap_node "Selesai" 2
buka_bingkai
pilih_bingkai "Pudar oval"
lihat oval-pudar-kosong
sisip_gambar foto1.png 6
lihat oval-pudar-terisi
read A0 B0 A1 B1 NC < <(kotak_kosong)
OX=$MX; OY=$MY
seret $OX $OY $(( OX + W * 14 / 100 )) $(( OY + H * 8 / 100 ))
tap_node "Selesai" 2
lihat oval-dipindah
# ---------- 7. Polaroid, film, keluarkan gambar ----------
buka_bingkai
pilih_bingkai "Polaroid"
sisip_gambar foto1.png 6
lihat polaroid-terisi
tap_node "Keluarkan" 3 && lihat gambar-dikeluarkan
tap_node "Urungkan" 3
lihat urungkan-keluarkan
tap_node "Selesai" 2
lihat semua-bingkai
# ---------- 8. Ekspor PDF dan buka ulang ----------
balik 3
adb shell "run-as $PKG rm -f files/ekspor-selesai.txt files/ekspor.pdf" < /dev/null
adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_ekspor_pdf $NID" >/dev/null 2>&1
r=""
for k in $(seq 1 40); do r=$(baca ekspor-selesai.txt); [ -n "$r" ] && break; sleep 2; done
echo "ekspor pdf: ${r:-TIDAK SELESAI}" | tee -a $OUT/hasil.txt
adb exec-out run-as $PKG cat files/ekspor.pdf > $OUT/bingkai.pdf
ls -la $OUT/bingkai.pdf | tee -a $OUT/hasil.txt
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id "$NID" >/dev/null 2>&1; sleep 8
lihat dibuka-ulang
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -80 > $OUT/logcat.txt
echo selesai

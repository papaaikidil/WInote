#!/usr/bin/env bash
# Slide beranimasi: animasi masuk (Tertulis, Membesar, Dari kanan), nomor langkah, transisi halaman,
# putar slide (ketuk, tombol keyboard), dan animasi tetap ada setelah catatan dibuka ulang.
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

# Foto contoh.
python3 - <<'PY'
from PIL import Image, ImageDraw
w, h = 1500, 1000
im = Image.new('RGB', (w, h)); d = ImageDraw.Draw(im)
for y in range(h):
    t = y / h
    d.line([(0, y), (w, y)], fill=(int(70 + 180 * t), int(140 + 70 * t), int(230 - 80 * t)))
d.ellipse([1000, 170, 1220, 390], fill=(255, 214, 102))
d.polygon([(0, 700), (380, 420), (760, 690), (1100, 470), (1500, 720), (1500, 1000), (0, 1000)], fill=(70, 150, 90))
d.rectangle([560, 610, 760, 780], fill=(200, 60, 50)); d.polygon([(540, 620), (660, 520), (780, 620)], fill=(120, 40, 40))
im.save('/tmp/foto1.png')
im = Image.new('RGB', (900, 600), (250, 236, 200)); d = ImageDraw.Draw(im)
for i, c in enumerate([(236, 80, 120), (250, 150, 60), (120, 90, 200)]):
    d.ellipse([60 + i * 280, 160, 300 + i * 280, 400], fill=c)
im.save('/tmp/foto2.png')
PY
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 8
taruh /tmp/foto1.png foto1.png
taruh /tmp/foto2.png foto2.png
sisip_gambar() { adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_gambar $1" >/dev/null 2>&1; sleep ${2:-5}; }
# Tulisan tangan bergelombang dengan pena (x0..x1 di tinggi y).
tulis() {
  local x0=$1 x1=$2 y=$3 k x yy
  adb shell input stylus motionevent DOWN $x0 $y </dev/null
  for k in $(seq 1 24); do
    x=$(( x0 + (x1 - x0) * k / 24 ))
    if [ $((k % 4)) -lt 2 ]; then yy=$(( y - 28 )); else yy=$(( y + 28 )); fi
    adb shell input stylus motionevent MOVE $x $yy </dev/null
  done
  adb shell input stylus motionevent UP $x1 $y </dev/null
  sleep 1
}
laso() { # kotak laso dengan pena: x0 y0 x1 y1
  local x0=$1 y0=$2 x1=$3 y1=$4 k
  adb shell input stylus motionevent DOWN $x0 $y0 </dev/null
  for k in 1 2 3 4; do adb shell input stylus motionevent MOVE $(( x0 + (x1 - x0) * k / 4 )) $y0 </dev/null; done
  for k in 1 2 3 4; do adb shell input stylus motionevent MOVE $x1 $(( y0 + (y1 - y0) * k / 4 )) </dev/null; done
  for k in 1 2 3 4; do adb shell input stylus motionevent MOVE $(( x1 - (x1 - x0) * k / 4 )) $y1 </dev/null; done
  for k in 1 2 3 4; do adb shell input stylus motionevent MOVE $x0 $(( y1 - (y1 - y0) * k / 4 )) </dev/null; done
  adb shell input stylus motionevent UP $x0 $y0 </dev/null
  sleep 2
}
cepat() { # ketuk/tombol lalu langsung potret: perintah, jeda, nama
  n=$((n+1)); local nm="$OUT/$(printf %02d $n)-$3.png"
  adb shell "$1; sleep $2; screencap -p /sdcard/c.png" </dev/null
  adb pull /sdcard/c.png "$nm" >/dev/null 2>&1
}
animasi() { # efek: nama chip
  tap_node "+ Animasi" 3 || tap_node "Animasi" 3 || return 1
  lihat "dialog-animasi-$2"
  tap_node "$1" 2
  tap_node "Terapkan" 3
}
alat() { find_node "Putar slide" | grep -q . || tap_node "Alat" 2; }

# ---------- 1. Catatan baru: tulisan + dua gambar, masing-masing beranimasi ----------
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 8
NID=$(idbaru 0)
echo "catatan: $NID" | tee -a $OUT/hasil.txt
tulis $((W * 32 / 100)) $((W * 58 / 100)) $((H * 87 / 100))
lihat sudah-ditulis
alat
lihat kelompok-alat
tap_node "Animasi" 2
lihat bilah-animasi
tap_node "Pilih" 2
laso $((W * 29 / 100)) $((H * 82 / 100)) $((W * 61 / 100)) $((H * 92 / 100))
lihat tulisan-terpilih
animasi "Tertulis" tertulis
sisip_gambar foto1.png 6
animasi "Membesar" membesar
sisip_gambar foto2.png 6
animasi "Dari kanan" dari-kanan
tap_node "Selesai" 2
lihat nomor-langkah
# ---------- 2. Halaman 2 dengan transisi Geser ----------
tap_node "Tambah halaman" 4
tulis $((W * 35 / 100)) $((W * 60 / 100)) $((H * 50 / 100))
alat
find_node "Transisi: Tanpa" | grep -q . || tap_node "Animasi" 2
tap_node "Transisi: Tanpa" 3 && lihat dialog-transisi
tap_node "Geser" 2
tap_node "Terapkan" 3
lihat transisi-diatur
# Kembali ke halaman 1 lalu putar dari sana.
tap_node "Halaman sebelumnya" 3 || adb shell input keyevent KEYCODE_PAGE_UP
sleep 2
lihat halaman-1
tap_node "Putar dari sini" 1 || { alat; tap_node "Putar slide" 1; }
sleep 1
shot slide-awal-menu
sleep 4
lihat slide-tanpa-petunjuk
adb shell input tap $((W / 2)) $((H * 4 / 100)); sleep 2
lihat menu-dibuka
adb shell input tap $((W / 2)) $((H * 4 / 100)); sleep 2
X=$((W * 80 / 100)); Y=$((H * 55 / 100))
cepat "input tap $X $Y" 0.35 langkah1-tertulis-tengah
sleep 6
lihat langkah1-selesai
cepat "input tap $X $Y" 0.15 langkah2-membesar-tengah
sleep 2
lihat langkah2-selesai
cepat "input tap $X $Y" 0.2 langkah3-dari-kanan-tengah
sleep 2
lihat langkah3-selesai
cepat "input tap $X $Y" 0.2 transisi-geser-tengah
sleep 2
lihat halaman2
cepat "input keyevent KEYCODE_DPAD_LEFT" 0.2 kembali-tengah
sleep 2
lihat kembali-ke-halaman1
adb shell input keyevent KEYCODE_PAGE_DOWN; sleep 2
adb shell input keyevent KEYCODE_PAGE_DOWN; sleep 2
lihat akhir-presentasi
adb shell input tap $X $Y; sleep 3
lihat keluar-ke-editor
# ---------- 3. Buka ulang: animasi masih ada ----------
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id "$NID" >/dev/null 2>&1; sleep 8
alat
tap_node "Animasi" 2
lihat dibuka-ulang-nomor
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -80 > $OUT/logcat.txt
echo selesai

#!/usr/bin/env bash
# Presentasi kanvas: zoom out antar frame, lampu sorot dan blur.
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
    if (t and html.unescape(t.group(1)).strip() == want) or (d and html.unescape(d.group(1)) == want):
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

A="$PKG/id.hananote.MainActivity"
perintah() { adb shell "am start -n $A --es uji_perintah $1" >/dev/null 2>&1; sleep ${2:-4}; }
cepat() { n=$((n+1)); local nm="$OUT/$(printf %02d $n)-$3.png"; adb shell "$1; sleep $2; screencap -p /sdcard/c.png" </dev/null; adb pull /sdcard/c.png "$nm" >/dev/null 2>&1; }
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell am start -W -n $A >/dev/null 2>&1; sleep 10
tap_node "Catatan Harian" 4
tap_node "Tambah catatan atau gambar" 3
lihat pilih-tambah
tap_node "Catatan baru" 3
lihat dialog-baru
find_node "Presentasi kanvas" | grep -q . || { adb shell input swipe $((W/2)) $((H*65/100)) $((W/2)) $((H*30/100)) 400; sleep 2; }
tap_node "Presentasi kanvas" 8
lihat susun
adb shell input keyevent 4; sleep 4
python3 -m pip install --quiet --break-system-packages pillow >/dev/null 2>&1 || python3 -m pip install --quiet pillow >/dev/null 2>&1
python3 - <<'IMG'
from PIL import Image, ImageDraw, ImageFont
w, h = 1600, 1130
im = Image.new('RGB', (w, h), (244, 241, 232)); d = ImageDraw.Draw(im)
try: f = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 64)
except Exception: f = ImageFont.load_default()
for name, color, x, y in [('1. Bahan', (46, 125, 90), .04, .07), ('2. Proses', (200, 96, 40), .63, .07), ('3. Hasil', (60, 90, 180), .34, .65)]:
    l, t = int(w * x) + 18, int(h * y) + 18
    r, b = int(w * (x + .33)) - 18, int(h * (y + .28)) - 18
    d.rounded_rectangle([l, t, r, b], 30, fill=color)
    d.text((l + 50, (t + b) // 2 - 36), name, fill=(255, 255, 255), font=f)
for k in range(9):
    d.line([(600 + k * 40, 120 + k * 50), (680 + k * 40, 130 + k * 50)], fill=(90, 90, 100), width=8)
im.save('/tmp/papan.png')
IMG
adb push /tmp/papan.png /data/local/tmp/papan.png >/dev/null
adb shell "run-as $PKG cp /data/local/tmp/papan.png files/papan.png" </dev/null
perintah foto-uji:papan.png 8
perintah kunjung-uji 4
perintah susun-uji 5
tap_node "Sorotan dan gerak" 3
lihat susun-sorotan
# geser "Masuk ke dalam frame" ke kanan: ketuk di bawah labelnya
XY=$(find_node "Masuk ke dalam frame  0%" | head -1); echo "label: $XY" >> $OUT/layar.txt
set -- $XY
[ -n "$2" ] && adb shell input tap $(($1+200)) $(($2+55)) && sleep 2
lihat susun-masuk-dalam
XY=$(find_node "Kecepatan kamera  1,0×" | head -1); set -- $XY
[ -n "$2" ] || { adb shell input swipe $((W*90/100)) $((H*80/100)) $((W*90/100)) $((H*30/100)) 500; sleep 2; }
lihat susun-gerak
tap_node "Tampilkan" 8
lihat semua-frame
R="$((W*80/100)) $((H/2))"
L="$((W*8/100)) $((H/2))"
cepat "input tap $R" 4 frame-1
adb shell "screenrecord --time-limit 7 --size 1280x900 /sdcard/r.mp4" </dev/null &
sleep 2; adb shell input tap $R; wait
adb pull /sdcard/r.mp4 $OUT/gerak.mp4 >/dev/null 2>&1
lihat frame-2
adb shell input tap $((W/2)) 60; sleep 2
lihat menu
adb shell input keyevent 111; sleep 3
adb shell wm size 1080x2340; adb shell wm density 420; sleep 5
perintah susun-uji 6
tap_node "Sorotan dan gerak" 3
lihat hp-susun
adb shell wm size reset; adb shell wm density reset
adb logcat -d | grep -E "FATAL EXCEPTION" -A20 | tail -60 > $OUT/logcat.txt
echo selesai

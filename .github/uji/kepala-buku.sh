#!/usr/bin/env bash
# Bentuk gambar sendiri: isi warna, bingkai foto, simpan, ekspor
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
python3 - <<'PY'
from PIL import Image, ImageDraw
w, h = 1600, 1000
im = Image.new('RGB', (w, h), (90, 140, 200)); d = ImageDraw.Draw(im)
d.ellipse([1150, 100, 1400, 350], fill=(255, 220, 120))
d.polygon([(0, 700), (500, 420), (900, 650), (1600, 480), (1600, 1000), (0, 1000)], fill=(50, 120, 80))
d.rectangle([60, 60, 260, 160], fill=(200, 40, 40))
im.save('/tmp/foto-buku.jpg', quality=90)
PY
adb push /tmp/foto-buku.jpg /sdcard/Pictures/foto-buku.jpg >/dev/null
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/foto-buku.jpg >/dev/null 2>&1
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 9
tap_node "Buku Pertama" 4
lihat 1-buku-bawaan
tap_node "Pilihan buku" 2
lihat 2-menu-buku
tap_node "Ganti foto kepala buku" 5
adb shell input tap 110 545; sleep 5
lihat 3-pas-foto-buku
read L T R B < <(find_bounds "Bingkai foto, geser dan cubit untuk mengatur")
if [ -n "$L" ]; then adb shell input swipe $(( (L+R)/2 )) $(( T + (B-T)/5 )) $(( (L+R)/2 )) $(( T + (B-T)*4/5 )) 700; sleep 2; fi
tap_node "Terapkan" 4
lihat 4-kepala-buku-baru
tap_node "Pilihan buku" 2
tap_node "Atur posisi foto kepala" 4
lihat 5-atur-posisi-buku
tap_node "Batal" 2
balik 3
lihat 6-beranda-tetap
tap_node "Buku Pertama" 4
tap_node "Pilihan buku" 2
tap_node "Foto kepala bawaan" 3
lihat 7-kembali-bawaan
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -60 > $OUT/logcat.txt
echo selesai

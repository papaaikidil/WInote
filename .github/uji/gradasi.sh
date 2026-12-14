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
taruh_berkas() { adb push "$1" /data/local/tmp/_f >/dev/null; adb shell "cat /data/local/tmp/_f | run-as $PKG sh -c 'cat > files/$2'"; }
python3 - <<'PY'
from PIL import Image, ImageDraw
w, h = 1600, 900
im = Image.new('RGB', (w, h)); d = ImageDraw.Draw(im)
for y in range(h):
    t = y / h
    d.line([(0, y), (w, y)], fill=(int(40 + 120 * t), int(70 + 60 * t), int(140 - 40 * t)))
d.ellipse([1150, 120, 1380, 350], fill=(255, 210, 120))
d.polygon([(0, 640), (500, 430), (900, 600), (1600, 420), (1600, 900), (0, 900)], fill=(40, 90, 60))
im.save('/tmp/kepala.jpg', quality=90)
PY
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 8
lihat 1-tablet-langit
taruh_berkas /tmp/kepala.jpg kepala_uji.jpg
adb shell am force-stop $PKG; sleep 1
adb shell "run-as $PKG cat shared_prefs/hana_prefs.xml" < /dev/null > /tmp/prefs.xml
python3 - <<'PY'
s = open('/tmp/prefs.xml').read()
s = s.replace('</map>', '    <string name="kepala_beranda">kepala_uji.jpg</string>\n</map>')
open('/tmp/prefs2.xml', 'w').write(s)
PY
adb push /tmp/prefs2.xml /data/local/tmp/prefs2.xml >/dev/null
adb shell "run-as $PKG cp /data/local/tmp/prefs2.xml shared_prefs/hana_prefs.xml" < /dev/null
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 9
lihat 2-tablet-foto
adb shell wm size 1080x2340; adb shell wm density 420; sleep 3
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 9
lihat 3-hp-foto
tap_node "Buku Pertama" 4
lihat 4-hp-isi-buku
adb shell wm size reset; adb shell wm density reset
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -60 > $OUT/logcat.txt
echo selesai

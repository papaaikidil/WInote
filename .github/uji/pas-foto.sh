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
im = Image.new('RGB', (w, h)); d = ImageDraw.Draw(im)
for y in range(h):
    t = y / h
    d.line([(0, y), (w, y)], fill=(int(250 - 60 * t), int(170 + 40 * t), int(90 + 60 * t)))
d.ellipse([1150, 100, 1400, 350], fill=(255, 240, 180))
d.polygon([(0, 700), (400, 450), (800, 680), (1200, 480), (1600, 720), (1600, 1000), (0, 1000)], fill=(60, 110, 70))
d.rectangle([40, 40, 200, 120], fill=(200, 40, 40))
im.save('/tmp/foto-uji.jpg', quality=90)
PY
adb push /tmp/foto-uji.jpg /sdcard/Pictures/foto-uji.jpg >/dev/null
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/foto-uji.jpg >/dev/null 2>&1
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 9
lihat 1-beranda
tap_node "Lainnya" 2
tap_node "Ganti latar beranda" 4
lihat 2-pemilih
adb shell uiautomator dump /sdcard/p.xml >/dev/null 2>&1; adb shell cat /sdcard/p.xml > $OUT/pemilih.xml
# ketuk gambar pertama di pemilih
read L T R B < <(python3 - <<'PY'
import re
s=open('/tmp/_x','w') if False else None
PY
)
python3 - <<'PY' > /tmp/tap.txt
import re,os
s=open(os.environ.get('OUT','.')+'/pemilih.xml').read()
m=re.findall(r'content-desc="(Photo[^"]*|[^"]*foto-uji[^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s)
if m:
    d,l,t,r,b=m[0]; print((int(l)+int(r))//2,(int(t)+int(b))//2)
PY
read X Y < /tmp/tap.txt
[ -z "$X" ] && { X=110; Y=545; }
adb shell input tap $X $Y; sleep 5
lihat 3-pas-foto
read L T R B < <(find_bounds "Bingkai foto, geser dan cubit untuk mengatur")
if [ -n "$L" ]; then
  adb shell input swipe $(( L + (R-L)*3/4 )) $(( (T+B)/2 )) $(( L + (R-L)/4 )) $(( (T+B)/2 )) 700; sleep 2
  lihat 4-digeser
fi
tap_node "Terapkan" 4
lihat 5-hasil
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 9
lihat 6-setelah-buka-ulang
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -80 > $OUT/logcat.txt
echo selesai

#!/usr/bin/env bash
# Audit tampilan di layar HP: layar emulator diubah jadi 1080 x 2400 (420 dpi, ukuran HP biasa), lalu layar-layar
# utama catatan dan gambar dipotret beserta pohon tampilannya (untuk dicek tombol terpotong / terlalu kecil).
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
W=${SIZE%x*}; H=${SIZE#*x}
echo "layar $W x $H, density $DEN" | tee $OUT/layar.txt
dp() { echo $(( $1 * DEN / 160 )); }
n=0
shot() { n=$((n+1)); adb exec-out screencap -p > "$OUT/$(printf %02d $n)-$1.png"; }
# Potret + pohon tampilan.
lihat() {
  n=$((n+1)); local nm="$OUT/$(printf %02d $n)-$1"
  adb exec-out screencap -p > "$nm.png"
  adb shell uiautomator dump /sdcard/ui.xml >> "$OUT/dump-log.txt" 2>&1
  adb pull /sdcard/ui.xml "$nm.xml" >/dev/null 2>&1
}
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

adb root; sleep 6; adb wait-for-device; sleep 4
adb shell id
# Perangkat sentuh emulator (multi-sentuh) untuk sendevent.
adb shell getevent -pl > $OUT/getevent.txt 2>&1
read TSDEV TSMX TSMY < <(python3 - $OUT/getevent.txt <<'PY'
import re, sys
txt = open(sys.argv[1], errors='ignore').read()
found = []
for blk in re.split(r'\nadd device \d+: ', '\n' + txt):
    m = re.match(r'(/dev/input/event\d+)', blk)
    if not m or 'ABS_MT_POSITION_X' not in blk:
        continue
    mx = re.search(r'ABS_MT_POSITION_X\s*:.*?max (\d+)', blk)
    my = re.search(r'ABS_MT_POSITION_Y\s*:.*?max (\d+)', blk)
    nm = re.search(r'name:\s*"([^"]*)"', blk)
    found.append((nm.group(1) if nm else '', m.group(1), mx.group(1), my.group(1)))
# Layar utama emulator = virtio_input_multi_touch_1 (yang lain untuk layar tambahan).
pick = [f for f in found if f[0].endswith('_1')] or found
if pick:
    print(*pick[0][1:])
PY
)
echo "sentuh: $TSDEV $TSMX $TSMY" | tee $OUT/sentuh.txt
gerak() {
  (cd /tmp && python3 $OLDPWD/.github/uji/gerak.py $TSDEV $TSMX $TSMY $W $H $DEN "$@")
  adb shell rm -rf /data/local/tmp/g
  adb push /tmp/g /data/local/tmp/ >/dev/null 2>&1
  adb shell sh /data/local/tmp/g/run.sh
  sleep 1.5
}
# Titik tengah tinta gelap (goresan) di layar: x y banyak-piksel.
tinta() {
  adb exec-out screencap -p > /tmp/s.png
  python3 - "$1" <<'PY' | tee -a $OUT/tinta.txt
import sys
from PIL import Image
im = Image.open('/tmp/s.png').convert('RGB'); W, H = im.size; px = im.load()
xs = ys = n = 0
for y in range(int(H * 0.30), int(H * 0.85), 3):
    for x in range(int(W * 0.12), W, 3):
        r, g, b = px[x, y]
        if r < 60 and g < 60 and b < 60:
            xs += x; ys += y; n += 1
print(sys.argv[1], (xs // n if n else -1), (ys // n if n else -1), n)
PY
}
# ---------- Catatan baru, tulis beberapa garis ----------
for k in 1 2 3; do
  adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE 2>&1 | tee -a $OUT/start.txt | grep -q "Status: ok" && break
  sleep 10
done
sleep 12
for k in 0 1 2 3 4; do
  adb shell input swipe $((W*30/100)) $((H*(48+k*3)/100)) $((W*70/100)) $((H*(48+k*3)/100)) 300; sleep 0.6
done
sleep 1
# ---------- Mode Pilih: dua jari mulai di atas goresan ----------
tap_node "Pilih" 2 || echo "PILIH TIDAK ADA"
lihat pilih-sebelum
tinta sebelum
gerak geser2v $((W*50/100)) $((H*51/100)) -$((H*25/100))
sleep 1
lihat pilih-geser-dua-jari
tinta sesudah-geser
# Satu goresan dipilih dengan ketukan, lalu dua jari menggeser mulai di atasnya.
adb shell input tap $((W*50/100)) $(( H*51/100 - H*25/100 )); sleep 2
lihat goresan-dipilih
tinta dipilih
gerak geser2v $((W*50/100)) $((H*26/100)) $((H*20/100))
sleep 1
lihat dipilih-geser-dua-jari
tinta dipilih-sesudah-geser
# Cubit dua jari (perkecil) mulai di atas goresan.
gerak cubit $((W*30/100)) $((H*46/100)) $((W*70/100)) $((H*46/100)) 40
sleep 1
lihat pilih-cubit
tinta sesudah-cubit
# ---------- Pembanding: mode Pena ----------
tap_node "Pena" 2 || tap_node "Pensil" 2 || true
gerak geser2v $((W*50/100)) $((H*50/100)) -$((H*15/100))
sleep 1
lihat pena-geser-dua-jari
tinta pena-sesudah-geser
adb logcat -d | grep -E "FATAL EXCEPTION" -A25 | tail -60 > $OUT/logcat.txt
echo selesai

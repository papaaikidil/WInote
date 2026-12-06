#!/usr/bin/env bash
# Rekam video presentasi: putar slide -> Rekam -> lanjut slide, jeda, lanjut, berhenti (tersimpan di Movies/WInote);
# presentasi mind map -> Rekam -> beberapa langkah -> keluar (otomatis tersimpan). Video ditarik untuk diperiksa.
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

python3 - <<'PY'
from PIL import Image, ImageDraw
w, h = 1200, 800
im = Image.new('RGB', (w, h)); d = ImageDraw.Draw(im)
for y in range(h):
    t = y / h
    d.line([(0, y), (w, y)], fill=(int(70 + 180 * t), int(140 + 70 * t), int(230 - 80 * t)))
d.ellipse([800, 130, 980, 310], fill=(255, 214, 102))
d.polygon([(0, 560), (300, 340), (600, 550), (880, 380), (1200, 580), (1200, 800), (0, 800)], fill=(70, 150, 90))
im.save('/tmp/foto1.png')
PY
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 8
cepat() { # perintah lalu langsung potret: perintah, jeda, nama
  n=$((n+1)); local nm="$OUT/$(printf %02d $n)-$3.png"
  adb shell "$1; sleep $2; screencap -p /sdcard/c.png" </dev/null
  adb pull /sdcard/c.png "$nm" >/dev/null 2>&1
}
ketik() { adb shell input text "$1"; sleep 1; }
grup() { find_node "$2" | grep -q . || tap_node "$1" 2; }


perintah() { adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_perintah $1" >/dev/null 2>&1; sleep ${2:-4}; }
pena() { # garis pena dari (x0,y0) ke (x1,y1) dalam 12 langkah
  local x0=$1 y0=$2 x1=$3 y1=$4
  adb shell input stylus motionevent DOWN $x0 $y0 </dev/null
  for k in $(seq 1 12); do
    adb shell input stylus motionevent MOVE $((x0 + (x1 - x0) * k / 12)) $((y0 + (y1 - y0) * k / 12 + (k % 2) * 25)) </dev/null
  done
  adb shell input stylus motionevent UP $x1 $y1 </dev/null
  sleep 1
}

adb shell pm grant $PKG android.permission.RECORD_AUDIO
# ---------- 1. Catatan dua halaman lalu Putar slide ----------
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 10
pena $((W*30/100)) $((H*35/100)) $((W*65/100)) $((H*36/100))
pena $((W*30/100)) $((H*45/100)) $((W*55/100)) $((H*47/100))
perintah halaman-baru 4
pena $((W*35/100)) $((H*40/100)) $((W*60/100)) $((H*60/100))
lihat catatan-siap
find_node "Putar slide" | grep -q . || tap_node "Alat" 2
tap_node "Putar slide" 4
lihat putar-mulai
tap_node "Rekam video presentasi" 3 || { adb shell input tap $((W/2)) $((H*3/100)); sleep 2; tap_node "Rekam video presentasi" 3; }
lihat merekam
X=$((W * 85 / 100)); Y=$((H * 60 / 100))
adb shell input tap $X $Y; sleep 3
lihat merekam-slide2
tap_node "Jeda rekaman" 2 && lihat jeda
sleep 2
tap_node "Lanjut merekam" 2
adb shell input tap $((W * 15 / 100)) $Y; sleep 2
tap_node "Berhenti dan simpan video" 5
lihat tersimpan
balik 3
# ---------- 2. Mind map: rekam lalu keluar (tersimpan otomatis) ----------
taruh /tmp/foto1.png foto1.png 2>/dev/null
perintah mindmap 5
perintah pilih-mindmap 3
tap_node "Presentasikan" 3
tap_node "Rekam video presentasi" 3 || { adb shell input tap $((W/2)) $((H*3/100)); sleep 2; tap_node "Rekam video presentasi" 3; }
lihat mind-merekam
for k in 1 2 3; do adb shell input tap $X $Y; sleep 2; done
lihat mind-langkah
balik 6
lihat mind-keluar
# ---------- 3. Berkas video ----------
adb shell ls -la /sdcard/Movies/WInote/ | tee -a $OUT/hasil.txt
adb shell content query --uri content://media/external/video/media --projection _display_name:_size:duration:width:height | tee -a $OUT/hasil.txt
mkdir -p $OUT/video
for f in $(adb shell ls /sdcard/Movies/WInote/ | tr -d '\r'); do adb pull "/sdcard/Movies/WInote/$f" $OUT/video/ >/dev/null 2>&1; done
ls -la $OUT/video | tee -a $OUT/hasil.txt
adb logcat -d -b crash > $OUT/crash.txt 2>&1
adb logcat -d | grep -i "MediaRecorder\|ShowRecorder\|rekam\|AndroidRuntime" | tail -60 > $OUT/log-rekam.txt
echo selesai | tee -a $OUT/hasil.txt

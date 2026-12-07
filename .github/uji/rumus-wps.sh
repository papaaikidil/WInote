#!/usr/bin/env bash
# Rumus ala WPS: ketuk sel menyisipkan alamat (berwarna), saran fungsi, fx, sel di halaman lain, dan rumus
# antarhalaman (Hal1!D2) yang ikut berubah bila tabel di halaman 1 diubah. Tablet dan ukuran HP.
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

adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 9
perintah tabel-rumus 5
perintah halaman-baru 5
perintah tabel-rumus 5
pelan() { local s="$1"; for ((k=0; k<${#s}; k++)); do adb shell input text "'${s:$k:1}'"; sleep 1.2; done; sleep 1; }
# Pemanasan (APK uji belum dioptimalkan): ketik sebentar lalu batal.
perintah sel:4:0 3
pelan 'xy'
adb shell input keyevent 67; adb shell input keyevent 67; sleep 2
# ---- 1. Rumus antarhalaman diketik langsung
perintah sel:4:3 3
pelan '=Hal1'
lihat antarhalaman-ketik-1
pelan '!D2+1'
lihat antarhalaman-ketik
adb shell "run-as $PKG sh -c 'cat files/crash/* 2>/dev/null'" < /dev/null > $OUT/app-crash-1.txt
adb logcat -d | grep -iE "AndroidRuntime|ANR in|FATAL|hananote" | tail -80 > $OUT/log-1.txt
# ---- 2. Ketuk sel menyisipkan alamat (=B2 lalu diganti B3, + B4)
perintah uji-ketuk-rumus 5
lihat ketuk-dua-alamat
# ---- Kecepatan: ketik teks biasa vs rumus (catatan "spent ... KeyEvent" dari sistem)
perintah sel:0:3 3
adb logcat -c
pelan 'abcd'
echo "biasa: $(adb logcat -d | grep -c 'spent.*KeyEvent')" | tee -a $OUT/hasil.txt
adb shell input keyevent 67; adb shell input keyevent 67; adb shell input keyevent 67; adb shell input keyevent 67
perintah sel:4:0 3
adb logcat -c
pelan '=SUM'
echo "rumus: $(adb logcat -d | grep -c 'spent.*KeyEvent')" | tee -a $OUT/hasil.txt
# ---- 3. Saran fungsi
perintah sel:4:2 3
pelan '=SU'
lihat saran-fungsi
# ---- 4. fx
perintah panel-rumus:1 3
lihat daftar-fungsi
tap_node "SUMIF(rentang; syarat; [rentang_jumlah])" 2
lihat sesudah-fx
# ---- 5. Sel di halaman lain
perintah panel-rumus:2 4
lihat daftar-halaman
tap_node "Hal1" 3
lihat sel-halaman-lain
tap_node "Sel D3" 2
tap_node "Selesai" 2
lihat sesudah-sisip-halaman-lain
# ---- 6. Selesai mengetik; ubah halaman 1, halaman 2 ikut
perintah sel:0:0 3
lihat hal2-hasil
perintah ke-halaman:1 4
perintah sel:1:1 3
adb shell input keyevent KEYCODE_MOVE_END; sleep 1
for k in 1 2 3 4 5; do adb shell input keyevent 67; done
ketik 100
perintah sel:0:0 3
perintah ke-halaman:2 4
lihat hal2-ikut-berubah
# ---- 7. HP
adb shell wm size 1080x2400; adb shell wm density 420; sleep 6
SIZE=$(adb shell wm size | tail -1 | sed 's/.*: //' | tr -d '\r'); W=${SIZE%x*}; H=${SIZE#*x}
perintah sel:4:0 3
pelan '=SUM'
perintah ketuk-sel:1:1 2
lihat hp-rumus
adb shell wm size reset; adb shell wm density reset
adb logcat -d -b crash > $OUT/crash.txt 2>&1
adb shell "run-as $PKG sh -c 'cat files/crash/* 2>/dev/null'" < /dev/null > $OUT/app-crash.txt
echo selesai | tee -a $OUT/hasil.txt

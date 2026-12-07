#!/usr/bin/env bash
# Tulisan tangan Arab: bahasa "Otomatis + Arab", goresan Arab dan Latin diubah jadi teks lewat pilihan, lalu
# tulisan Arab yang tetap berupa coretan dicari dengan kata berharakat.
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
A=.github/uji/aset
for f in arab-salam.json latin-pagi.json arab-basmalah.json arab-kitab.json cari-arab.txt; do taruh $A/$f $f; done
# ---- 1. Bahasa Otomatis + Arab (unduh kamus Indonesia dan Arab)
perintah bahasa-tulisan:AUTO_AR 3
lihat unduh-kamus
for k in $(seq 1 30); do
  sleep 4
  adb shell uiautomator dump /sdcard/k.xml >/dev/null 2>&1
  adb shell cat /sdcard/k.xml 2>/dev/null | grep -oE "Kamus siap[^\"]*|Kamus belum[^\"]*" | head -1 | tee -a $OUT/hasil.txt | grep -q . && break
done
sleep 5
lihat kamus-siap
adb logcat -d | grep -iE "digital|ink|mlkit|model" | tail -40 > $OUT/log-kamus.txt
# ---- 2. Goresan Arab → teks
perintah tulis-goresan:arab-salam.json 4
lihat goresan-salam
perintah jadi-teks 20
lihat salam-jadi-teks
perintah teks-halaman 3
echo "== sesudah salam" >> $OUT/hasil.txt; baca uji-teks.txt >> $OUT/hasil.txt
# ---- 3. Goresan Latin di mode yang sama tetap dibaca Latin
perintah tulis-goresan:latin-pagi.json 4
perintah jadi-teks 20
lihat pagi-jadi-teks
perintah teks-halaman 3
echo "== sesudah latin" >> $OUT/hasil.txt; baca uji-teks.txt >> $OUT/hasil.txt
# ---- 4. Tulisan Arab dibiarkan coretan, dicari dengan kata berharakat
perintah tulis-goresan:arab-basmalah.json 4
perintah lepas-pilihan 2
perintah uji-cari:cari-arab.txt 25
lihat cari-arab
echo "== cari" >> $OUT/hasil.txt; baca uji-cari.txt >> $OUT/hasil.txt
balik 2
# ---- 5. Bahasa Arab saja
perintah bahasa-tulisan:AR 6
perintah tulis-goresan:arab-kitab.json 4
perintah jadi-teks 20
lihat kitab-jadi-teks
perintah teks-halaman 3
echo "== sesudah kitab" >> $OUT/hasil.txt; baca uji-teks.txt >> $OUT/hasil.txt
adb logcat -d | grep -iE "AndroidRuntime|FATAL|hananote|digital" | tail -80 > $OUT/log.txt
adb logcat -d -b crash > $OUT/crash.txt 2>&1
adb shell "run-as $PKG sh -c 'cat files/crash/* 2>/dev/null'" < /dev/null > $OUT/app-crash.txt
echo selesai | tee -a $OUT/hasil.txt

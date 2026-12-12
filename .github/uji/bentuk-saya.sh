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

baca() { adb shell "run-as $PKG cat files/$1" < /dev/null 2>/dev/null; }
taruh() { adb push "$1" /data/local/tmp/$2 >/dev/null; adb shell "run-as $PKG cp /data/local/tmp/$2 files/$2" < /dev/null; }
sisip_gambar() { adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_gambar $1" >/dev/null 2>&1; sleep ${2:-5}; }
python3 -m pip install --quiet --break-system-packages pillow >/dev/null 2>&1 || true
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
taruh /tmp/foto1.png foto1.png

# Jari menggambar deretan titik (px) tanpa putus.
gambar() {
  local first=1 px py x y k
  set -- "$@"
  while [ $# -ge 2 ]; do
    x=$1; y=$2; shift 2
    if [ $first = 1 ]; then adb shell input motionevent DOWN $x $y; first=0
    else
      for k in 1 2 3; do adb shell input motionevent MOVE $(( px + (x - px) * k / 3 )) $(( py + (y - py) * k / 3 )); done
    fi
    px=$x; py=$y
  done
  adb shell input motionevent UP $px $py
  sleep 2
}
# Bintang lima ujung kasar (goyang) di dalam kotak gambar, dari titik kiri atas kotak (X0,Y0).
bintang() {
  local X0=$1 Y0=$2
  gambar $((X0+$(dp 130))) $((Y0+$(dp 20))) $((X0+$(dp 160))) $((Y0+$(dp 95))) $((X0+$(dp 245))) $((Y0+$(dp 100))) \
    $((X0+$(dp 180))) $((Y0+$(dp 150))) $((X0+$(dp 205))) $((Y0+$(dp 235))) $((X0+$(dp 130))) $((Y0+$(dp 190))) \
    $((X0+$(dp 55))) $((Y0+$(dp 235))) $((X0+$(dp 80))) $((Y0+$(dp 150))) $((X0+$(dp 15))) $((Y0+$(dp 100))) \
    $((X0+$(dp 100))) $((Y0+$(dp 95))) $((X0+$(dp 128))) $((Y0+$(dp 28)))
}
idbaru() { baca hana/notes.json | python3 -c "import json,sys; a=sorted(json.load(sys.stdin), key=lambda n: -n['created']); print(a[$1]['id'])"; }

# ---------- 1. Catatan baru → Sisipkan → Bentuk → Gambar bentuk sendiri ----------
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 9
lihat editor-baru
find_node "Bentuk" | grep -q . || tap_node "Sisipkan" 2
tap_node "Bentuk" 3
lihat pemilih-bentuk
tap_node "Gambar bentuk sendiri" 3
lihat kanvas-gambar
read L T R B < <(find_bounds "Gambar di sini")
X0=$(( L - $(dp 16) )); Y0=$(( T - $(dp 16) ))
echo "kotak gambar mulai di $X0 $Y0" | tee -a $OUT/hasil.txt
bintang $X0 $Y0
lihat sesudah-digambar
# ---------- 2. Isi warna ----------
tap_node "Isi warna" 4
lihat bentuk-warna-terpasang
tap_node "Isi" 2 && lihat menu-isi
adb shell input keyevent 4; sleep 1
tap_node "Selesai" 2 || true
# ---------- 3. Bingkai foto dari daftar Bentuk saya ----------
find_node "Bingkai" | grep -q . || tap_node "Sisipkan" 2
tap_node "Bingkai" 3
lihat pemilih-bingkai
read L T R B < <(find_bounds "Bentuk saya · tahan lama untuk menghapus")
if [ -n "$L" ]; then adb shell input tap $(( L + $(dp 31) )) $(( B + $(dp 37) )); sleep 4; else echo "DAFTAR BENTUK SAYA TIDAK ADA" | tee -a $OUT/hasil.txt; fi
lihat bingkai-bentuk-saya
sisip_gambar foto1.png 6
lihat bingkai-terisi
tap_node "Selesai" 2 || true
lihat dua-benda
# ---------- 4. Ekspor PDF, buka ulang ----------
NID=$(idbaru 0)
echo "catatan: $NID" | tee -a $OUT/hasil.txt
adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_ekspor_pdf $NID" >/dev/null 2>&1
r=""
for k in $(seq 1 40); do r=$(baca ekspor-selesai.txt); [ -n "$r" ] && break; sleep 2; done
echo "ekspor pdf: ${r:-TIDAK SELESAI}" | tee -a $OUT/hasil.txt
adb exec-out run-as $PKG cat files/ekspor.pdf > $OUT/bentuk-saya.pdf
ls -la $OUT/bentuk-saya.pdf | tee -a $OUT/hasil.txt
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id "$NID" >/dev/null 2>&1; sleep 8
lihat dibuka-ulang
# Daftar tetap ada setelah aplikasi ditutup.
find_node "Bentuk" | grep -q . || tap_node "Sisipkan" 2
tap_node "Bentuk" 3
lihat daftar-masih-ada
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -80 > $OUT/logcat.txt
echo selesai

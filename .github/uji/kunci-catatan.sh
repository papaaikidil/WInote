#!/usr/bin/env bash
# Rumus di tabel (jendela Rumus, ketik "=...", hasil ikut berubah, Jumlahkan sel terpilih) dan dua catatan
# berdampingan (buka, tulis dengan pena di samping, kunci, tukar, seret pembatas, tegak, buka ulang, tutup).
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

# ---------- Kunci catatan (sidik jari/wajah/PIN HP) + Catatan cepat dari ikon aplikasi ----------
echo "== pintasan terdaftar ==" | tee -a $OUT/hasil.txt
adb shell dumpsys shortcut 2>/dev/null | grep -E "catatan_cepat|Catatan cepat" | head -6 | tee -a $OUT/hasil.txt

# Tanpa kunci layar: menu Kunci catatan mengarahkan ke Pengaturan.
adb shell am start -W -a id.hananote.action.NEW_NOTE -n $PKG/id.hananote.MainActivity -f 0x10008000 >/dev/null 2>&1
sleep 7
lihat catatan-cepat
NID=$(idbaru 0)
JUDUL=$(baca hana/notes.json | python3 -c "import json,sys; a=[n for n in json.load(sys.stdin) if n['id']=='$NID']; print(a[0]['title'])")
echo "catatan cepat: $NID '$JUDUL'" | tee -a $OUT/hasil.txt
pena $((W*30/100)) $((H*30/100)) $((W*70/100)) $((H*34/100))
pena $((W*30/100)) $((H*40/100)) $((W*60/100)) $((H*38/100))
sleep 2
balik 3
lihat pustaka
tahan() { local p; p=$(find_node "$1"); [ -z "$p" ] && { echo "TIDAK KETEMU: $1" | tee -a $OUT/hilang.txt; return 1; }; set -- $p; adb shell input swipe $1 $2 $1 $2 1100; sleep 2; }
tahan "$JUDUL"
lihat menu-catatan
tap_node "Kunci catatan" 3
lihat tanpa-kunci-layar

# Pasang PIN HP lalu kunci catatannya.
balik 2
adb shell locksettings set-pin 1234 | tee -a $OUT/hasil.txt
sleep 2
tahan "$JUDUL"
tap_node "Kunci catatan" 4
lihat minta-pin-kunci
ketik 1234; adb shell input keyevent 66; sleep 4
echo "terkunci: $(baca hana/notes.json | python3 -c "import json,sys; print([n.get('locked',False) for n in json.load(sys.stdin) if n['id']=='$NID'])")" | tee -a $OUT/hasil.txt
lihat pustaka-terkunci

# Membuka catatan terkunci: layar kunci + permintaan PIN.
tap_node "$JUDUL" 4
lihat buka-minta-pin
ketik 1234; adb shell input keyevent 66; sleep 4
lihat sesudah-pin
# Ditutup lalu dibuka lagi: terkunci lagi.
balik 3
tap_node "$JUDUL" 4
lihat buka-lagi
balik 2
lihat batal-pin
balik 3

# Lepas kunci.
tahan "$JUDUL"
lihat menu-terkunci
tap_node "Lepas kunci" 4
ketik 1234; adb shell input keyevent 66; sleep 4
echo "sesudah lepas: $(baca hana/notes.json | python3 -c "import json,sys; print([n.get('locked',False) for n in json.load(sys.stdin) if n['id']=='$NID'])")" | tee -a $OUT/hasil.txt
lihat pustaka-lepas
adb shell locksettings clear --old 1234 | tee -a $OUT/hasil.txt
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A12 | tail -60 > $OUT/logcat.txt

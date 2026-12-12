#!/usr/bin/env bash
# Pustaka latar kertas dan tombol kirim teks ke AI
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

# Pembacaan layar diulang bila uiautomator gagal (jangan memakai berkas lama).
find_bounds() {
  local ok=""
  for t in 1 2 3 4; do
    adb shell rm -f /sdcard/ui.xml
    if adb shell uiautomator dump /sdcard/ui.xml 2>&1 | tee -a "$OUT/dump-log.txt" | grep -q dumped; then ok=1; break; fi
    sleep 1
  done
  [ -z "$ok" ] && return 0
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
# Mengetik huruf demi huruf (input text sekaligus kehilangan huruf di emulator).
ketik1() { local s="$1" ch; for ((i=0; i<${#s}; i++)); do ch="${s:$i:1}"; [ "$ch" = " " ] && ch="%s"; adb shell "input text '$ch'"; sleep 0.3; done; sleep 1; }
buka_buku() { find_node "Buku Pertama" | grep -q . && tap_node "Buku Pertama" 3; }
# Layar tetap menyala selama uji (menunggu notifikasi bisa beberapa menit).
adb shell svc power stayon true
adb shell settings put system screen_off_timeout 1800000
tahan() { local p; p=$(find_node "$1"); [ -z "$p" ] && { echo "TIDAK KETEMU: $1" | tee -a $OUT/hilang.txt; return 1; }; set -- $p; adb shell input swipe $1 $2 $1 $2 1100; sleep 2; }
ke_rak() { for k in 1 2 3 4; do find_node "WInote" | grep -q . && return 0; balik 2; done; adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 3; }
kunci_status() { baca hana/notes.json | python3 -c "import json,sys; print([n.get('locked',False) for n in json.load(sys.stdin) if n['id']=='$1'])"; }


python3 - <<'PY'
from PIL import Image, ImageDraw
for name, c in (("lt1.png", (255, 214, 214)), ("lt2.png", (200, 230, 255)), ("lt3.png", (210, 245, 210))):
    im = Image.new("RGB", (1200, 1700), c); d = ImageDraw.Draw(im)
    for y in range(0, 1700, 80): d.line([(0, y), (1200, y)], fill=(120, 120, 120), width=3)
    im.save("/tmp/" + name)
PY
taruh /tmp/lt1.png lt1.png; taruh /tmp/lt2.png lt2.png; taruh /tmp/lt3.png lt3.png
buka_buku; sleep 2
tap_node "Catatan baru" 2; sleep 2
tap_node "Buat" 2; sleep 5
adb shell am start -n $PKG/id.hananote.MainActivity --es uji_latar lt1.png,lt2.png,lt3.png >/dev/null 2>&1; sleep 3
tap_node "Pilihan lain" 2; sleep 2
tap_node "Pengaturan kertas" 2; sleep 3; lihat pustaka
adb shell input tap $((1037*W/2560)) $((1410*H/1800)); sleep 2; adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*20/100)) 300; sleep 2; lihat dipilih
tap_node "Terapkan" 2; sleep 4; lihat halaman-berlatar
tap_node "Pilihan lain" 2; sleep 2
tap_node "Pengaturan kertas" 2; sleep 3; lihat pustaka-lagi
adb shell input keyevent KEYCODE_BACK; sleep 2
adb shell am start -n $PKG/id.hananote.MainActivity --es uji_ai_teks "Halo dunia. Ini uji teks dari catatan." >/dev/null 2>&1; sleep 14; lihat panel
tap_node "Ringkas" 2; sleep 4; lihat kirim-ringkas
adb logcat -d -b crash > $OUT/crash.txt 2>&1
grep -c "FATAL EXCEPTION" $OUT/crash.txt | tee -a $OUT/hasil.txt
echo selesai | tee -a $OUT/hasil.txt

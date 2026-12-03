#!/usr/bin/env bash
# Kartu penjelasan mind map: GIF bergerak, video (tanpa suara, M untuk suara), suara kartu, bingkai media, bentuk,
# warna, dan gambar latar kartu; jendela kartu penjelasan dengan pratinjau.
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
python3 - <<'PY'
from PIL import Image, ImageDraw
im = Image.new('RGB', (600, 400), (40, 90, 140))
d = ImageDraw.Draw(im)
for k in range(0, 600, 40):
    d.line([(k, 0), (k + 200, 400)], fill=(70, 130, 180), width=14)
im.save('/tmp/latar.png')
PY
A=.github/uji/aset
taruh /tmp/foto1.png foto1.png
taruh /tmp/latar.png latar.png
taruh $A/uji-gerak.gif uji-gerak.gif
taruh $A/uji-video.mp4 uji-video.mp4
taruh $A/uji-suara.m4a uji-suara.m4a

# ---------- 1. Mind map dengan kartu bermedia ----------
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 8
NID=$(idbaru 0)
echo "catatan: $NID" | tee -a $OUT/hasil.txt
perintah mindmap 5
perintah "kartu:0:suara=uji-suara.m4a\;bentuk=TICKET\;warna=#27324A" 3
perintah "kartu:1:gambar=uji-gerak.gif\;bingkai=CIRCLE\;bentuk=BUBBLE" 3
perintah "kartu:2:video=uji-video.mp4\;bingkai=ROUNDED\;bentuk=STICKY\;teks=Video_promosi_di_pasar_minggu." 3
perintah "kartu:5:gambar=foto1.png\;bingkai=POLAROID\;latar=latar.png\;jelas=0.2\;bentuk=ROUND\;warna=#DDEBFA" 3
lihat mindmap-bermedia
# Jendela kartu penjelasan (mind map harus terpilih dulu): ide "Pemasaran" (video), "Produk" (GIF), lalu
# "Modal awal" diatur lewat jendelanya.
gulir() { adb shell input swipe $((W / 2)) $((H * 72 / 100)) $((W / 2)) $((H * 28 / 100)) 500; sleep 1.5; }
perintah pilih-mindmap 3
perintah penjelasan:2 6
lihat dialog-video
tap_node "Batal" 2
perintah pilih-mindmap 3
perintah penjelasan:1 6
lihat dialog-gif
gulir
lihat dialog-gif-bingkai
tap_node "Batal" 2
perintah pilih-mindmap 3
perintah penjelasan:4 5
tap_node "Penjelasan" 2
ketik "Modal%sawal%sRp15%sjuta."
balik 1
gulir; gulir; gulir
lihat dialog-modal-bawah
tap_node "Kertas tempel" 2
lihat dialog-modal-kertas
tap_node "Simpan" 3
perintah pilih-mindmap 3
lihat mindmap-siap
# ---------- 2. Presentasi ----------
# Urutan: 0 ide utama, 1 kartu ide utama (suara), 2 cabang ide utama, 3 Produk (GIF), 4 cabang Keuangan,
# 5 Modal awal (kertas tempel), 6 Laba (latar + polaroid), 7 Pemasaran (video), 8 seluruh peta.
tap_node "Presentasikan" 1
sleep 4
X=$((W * 82 / 100)); Y=$((H * 55 / 100))
nx() { adb shell input tap $X $Y; sleep ${1:-2.5}; }
nx 2.5
lihat kartu-ide-utama-suara
adb shell input keyevent KEYCODE_S; sleep 1
lihat suara-dihentikan
nx; nx 3
lihat kartu-gif-1
sleep 0.4
lihat kartu-gif-2
nx; nx 3
lihat kartu-modal-kertas
nx 3
lihat kartu-laba-latar-polaroid
nx 3
lihat kartu-video-1
sleep 1
lihat kartu-video-2
adb shell input keyevent KEYCODE_M; sleep 1
lihat video-bersuara
nx 3
lihat akhir
adb shell input keyevent KEYCODE_ESCAPE; sleep 3
# ---------- 3. Buka ulang: tersimpan ----------
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id "$NID" >/dev/null 2>&1; sleep 8
perintah pilih-mindmap 3
perintah penjelasan:5 6
lihat dibuka-ulang-dialog-laba
tap_node "Batal" 2
baca hana/notes/$NID/pages.json > /dev/null 2>&1
adb shell "run-as $PKG ls files/hana/notes/$NID" < /dev/null > $OUT/berkas.txt 2>&1
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime: |MediaPlayer.*error|ImageDecoder" -A6 | tail -80 > $OUT/logcat.txt
echo selesai

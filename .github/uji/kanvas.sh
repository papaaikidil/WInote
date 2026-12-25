#!/usr/bin/env bash
# Presentasi kanvas: susun, kamera terbang, mode baca.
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

# Presentasi kanvas dari tombol di rak.
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 8
tap_node "Buat" 7
balik 3
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 4
lihat beranda
tap_node "Tambah" 2; lihat menu-tambah
tap_node "Catatan baru" 3; lihat pilih-buku
[ -z "$(find_node "Presentasi kanvas")" ] && tap_node "Buku Pertama" 3
lihat dialog-baru
tap_node "Presentasi kanvas" 8; lihat susun-kosong
tap_node "+ Kotak" 2; tap_node "+ Kotak" 2; lihat dua-kotak
tap_node "Selesai" 3
perintah mindmap 5
perintah gambar 5
lihat kanvas-terisi
perintah pilih-mindmap 2
tap_node "Presentasi" 2; lihat tab-presentasi
tap_node "Susun kanvas" 4; lihat susun-isi
c=$(find_node "Halaman kanvas")
tap_node "Adegan 2" 1
p=$(find_bounds "Halaman kanvas"); set -- $p
if [ -n "$1" ]; then
  W2=$(( $3 - $1 )); H2=$(( $4 - $2 ))
  adb shell input swipe $(( $1 + W2*30/100 )) $(( $2 + H2*22/100 )) $(( $1 + W2*55/100 )) $(( $2 + H2*55/100 )) 900; sleep 2
fi
lihat susun-digeser
tap_node "Tampilkan" 6; shot tampil-0
for i in 1 2 3 4; do cepat "input tap $((W * 80 / 100)) $((H / 2))" 0.4 terbang-$i; sleep 3; shot adegan-$i; done
adb shell input tap $((W * 10 / 100)) $((H / 2)); sleep 3; shot mundur
balik 3; lihat sesudah-tampil
perintah mode-baca 3; lihat mode-baca
# ---------- font dan warna teks mind map ----------
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 8
tap_node "Buat" 7
perintah mindmap 5
perintah pilih-mindmap 3
p=$(find_node "Sunting"); [ -z "$p" ] && tap_node "Tampilkan bilah seleksi" 2
tap_node "Sunting" 3
lihat peta-awal
gulir() { adb shell input swipe $((W/2)) $((H*65/100)) $((W/2)) $((H*35/100)) 600; sleep 2; }
tap_node "Teks ide" 3; lihat dialog-teks
tap_node "Warna ide" 1; tap_node "Pakai font Serif" 1; lihat pilih
tap_node "Terapkan ke semua ide" 1
gulir; lihat dialog-bawah
tap_node "Simpan" 3; lihat peta-sesudah
tap_node "+ Cabang" 3; lihat cabang-baru
tap_node "Selesai mengetik" 2
tap_node "Penjelasan" 3
adb shell input text Kebun; sleep 1
for i in 1 2 3; do gulir; lihat kartu-gulir-$i; done
tap_node "Pakai font Sambung" 1; gulir; tap_node "Pakai font Serif" 1; lihat kartu-pilih
tap_node "Simpan" 3; tap_node "Selesai" 3; lihat sesudah-selesai
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 8
tap_node "Catatan $(adb shell date +%-d | tr -d '\r') Des" 7
lihat mulai-ulang
perintah pilih-mindmap 3
tap_node "Presentasikan" 3; lihat jendela; tap_node "Mulai" 6
for i in 1 2 3 4 5 6; do adb shell input tap $((W * 80 / 100)) $((H / 2)); sleep 3; shot presentasi-$i; done
adb logcat -d | grep -iE "FATAL|AndroidRuntime: java" | tail -40 > $OUT/logcat.txt
echo selesai

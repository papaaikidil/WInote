#!/usr/bin/env bash
# Presentasi mind map ala Prezi: cabang, kartu penjelasan, kamera zoom/terbang, loncat ke ide, tombol keyboard.
# Juga: tombol "Papan tulis" dan "Transisi" di grup Halaman.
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

# ---------- 1. Catatan baru dengan mind map bercabang ----------
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 8
NID=$(idbaru 0)
echo "catatan: $NID" | tee -a $OUT/hasil.txt
grup "Alat" "Papan tulis"
lihat alat-papan-tulis
grup "Halaman" "Transisi"
lihat grup-halaman
tap_node "Transisi" 3 && lihat dialog-transisi
tap_node "Batal" 2
perintah() { adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_perintah $1" >/dev/null 2>&1; sleep ${2:-4}; }
taruh /tmp/foto1.png foto1.png
perintah mindmap 5
lihat mindmap-contoh
# Kartu penjelasan lewat jendelanya: ide "Modal awal" (nomor 4) diberi penjelasan.
perintah penjelasan:4 4
lihat dialog-penjelasan
tap_node "Penjelasan" 2
ketik "Modal%sawal%sRp15%sjuta:%salat%ssuling,%sbahan%sbaku%s2%sbulan,%sdan%skemasan."
lihat penjelasan-diisi
tap_node "Simpan" 3
lihat tanda-penjelasan
perintah pilih-mindmap 3
# ---------- 2. Pilih mind map lalu Presentasikan ----------
lihat mindmap-terpilih
tap_node "Presentasikan" 1
sleep 1
shot mulai-ide-utama
sleep 4
lihat langkah1
X=$((W * 80 / 100)); Y=$((H * 60 / 100))
for k in 2 3 4 5 6 7 8; do
  cepat "input tap $X $Y" 0.5 "langkah$k-tengah"
  sleep 2
  lihat "langkah$k-selesai"
done
cepat "input tap $X $Y" 0.6 langkah9-tengah
sleep 2
lihat langkah9-akhir
# Ketuk dua kali ide utama (di tengah peta) untuk loncat ke sana.
adb shell "input tap $((W / 2)) $((H / 2)) & sleep 0.15; input tap $((W / 2)) $((H / 2))"; sleep 3
lihat loncat-ke-ide-utama
cepat "input keyevent KEYCODE_DPAD_RIGHT" 0.5 tombol-kanan-tengah
sleep 2
lihat tombol-kanan
adb shell input keyevent KEYCODE_ESCAPE; sleep 3
lihat keluar
# ---------- 3. Buka ulang: penjelasan tersimpan ----------
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id "$NID" >/dev/null 2>&1; sleep 8
perintah pilih-mindmap 3
tap_node "Presentasikan" 4
for k in 1 2 3 4 5 6; do adb shell input keyevent KEYCODE_DPAD_RIGHT; sleep 1.6; done
sleep 2
lihat dibuka-ulang-kartu
adb shell input keyevent KEYCODE_ESCAPE; sleep 2
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -80 > $OUT/logcat.txt
echo selesai

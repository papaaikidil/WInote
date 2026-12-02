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

# ---------- 1. Rumus di tabel ----------
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 8
A=$(idbaru 0)
echo "catatan A (tabel): $A" | tee -a $OUT/hasil.txt
perintah tabel-rumus 5
lihat tabel-contoh
perintah sel:4:3 3
lihat sel-jumlah-diketik
perintah rumus 3
lihat jendela-rumus
tap_node "Jumlah di atas" 2 && lihat rumus-jumlah-atas
tap_node "Pasang" 3 && lihat jumlah-terpasang
# Angka diubah: total baris dan jumlah ikut berubah (selagi mengetik pun).
perintah sel:2:1 3
adb shell input keyevent 67; adb shell input keyevent 67; sleep 1
ketik 20
lihat angka-diubah-selagi-mengetik
# Rumus diketik langsung di sel: selama diketik rumusnya yang tampil.
perintah sel:4:2 3
adb shell "input text '=MAX(C2:C4)'" ; sleep 2
lihat rumus-diketik
perintah sel:0:0 3
lihat rumus-max-hasil
# Pilih B2:B4 lalu Jumlahkan.
perintah sel:1:1 3
perintah pilih-sel:1:1:3:1 3
lihat sel-dipilih
perintah jumlahkan 3
lihat jumlahkan-hasil
# Rumus salah: pesan jelas.
perintah sel:4:0 3
perintah rumus 3
tap_node "Kolom rumus" 2
adb shell input keyevent KEYCODE_MOVE_END; sleep 1
adb shell "input text 'B2/0'"; sleep 2
lihat rumus-bagi-nol
balik 2
tap_node "Batal" 2
# Rumus diketik di jendela Rumus lalu dipasang dengan tombol selesai di keyboard.
perintah sel:4:0 3
perintah rumus 3
tap_node "Kolom rumus" 2
adb shell input keyevent KEYCODE_MOVE_END; sleep 1
adb shell "input text 'AVERAGE(C2:C4)'"; sleep 2
lihat rumus-rata-diketik
adb shell input keyevent KEYCODE_ENTER; sleep 3
lihat rumus-rata-terpasang
# Buka ulang: rumus dan hasilnya tersimpan.
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id "$A" >/dev/null 2>&1; sleep 8
lihat dibuka-ulang

# ---------- 2. Dua catatan berdampingan ----------
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 8
B=$(idbaru 0)
echo "catatan B (mind map): $B" | tee -a $OUT/hasil.txt
taruh /tmp/foto1.png foto1.png
perintah mindmap 5
grup "Alat" "Berdampingan"
lihat alat-berdampingan
tap_node "Berdampingan" 3 && lihat pilih-catatan-samping
tap_node "Batal" 2
perintah samping:$A 6
lihat berdampingan
# Tulis dengan pena di catatan samping (kanan).
pena $((W * 64 / 100)) $((H * 70 / 100)) $((W * 90 / 100)) $((H * 72 / 100))
pena $((W * 64 / 100)) $((H * 76 / 100)) $((W * 86 / 100)) $((H * 78 / 100))
lihat tulis-di-samping
# Geser halaman samping dengan jari (tidak menulis).
adb shell input swipe $((W * 75 / 100)) $((H * 60 / 100)) $((W * 75 / 100)) $((H * 45 / 100)) 400; sleep 2
lihat jari-geser-samping
# Kunci: pena tidak menulis.
tap_node "Kunci catatan di samping" 2
pena $((W * 64 / 100)) $((H * 50 / 100)) $((W * 90 / 100)) $((H * 52 / 100))
lihat dikunci
tap_node "Buka kunci catatan di samping" 2
# Seret pembatas ke kiri.
P=$(find_node "Pembatas catatan")
if [ -n "$P" ]; then set -- $P; adb shell input swipe $1 $2 $(($1 - W / 8)) $2 600; sleep 2; fi
lihat pembatas-digeser
# Tukar: A jadi utama, B di samping.
tap_node "Tukar catatan" 8 && lihat ditukar
# Buka ulang A: B tetap di samping.
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id "$A" >/dev/null 2>&1; sleep 9
lihat dibuka-ulang-berdampingan
# Tegak: atas-bawah.
adb shell settings put system user_rotation 1; sleep 6
lihat tegak
adb shell settings put system user_rotation 0; sleep 6
tap_node "Tutup catatan di samping" 3 && lihat ditutup
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -80 > $OUT/logcat.txt
echo selesai

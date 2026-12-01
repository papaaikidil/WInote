#!/usr/bin/env bash
# Widget "Satu catatan" berisi PDF 18 halaman: digulir cepat, lalu diperiksa apakah butir sempat tampil "Loading…"
# (tanda gambar halaman baru digambar saat digulir, yang membuat daftar tersentak-sentak).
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
shot() { n=$((n+1)); adb exec-out screencap -p > "$OUT/$(printf %02d $n)-$1.png"; }
# Potret + pohon tampilan.
lihat() {
  n=$((n+1)); local nm="$OUT/$(printf %02d $n)-$1"
  adb exec-out screencap -p > "$nm.png"
  adb shell uiautomator dump /sdcard/ui.xml >> "$OUT/dump-log.txt" 2>&1
  adb pull /sdcard/ui.xml "$nm.xml" >/dev/null 2>&1
}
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
idbaru() { baca hana/notes.json | python3 -c "import json,sys; a=sorted(json.load(sys.stdin), key=lambda n: -n['created']); print(a[$1]['id'])"; }
# Batas daftar widget (resource-id note_list) di layar.
daftar_widget() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml $OUT/ui-widget.xml >/dev/null 2>&1
  python3 - $OUT/ui-widget.xml <<'PY'
import re, sys
xml = open(sys.argv[1], encoding='utf-8', errors='ignore').read()
for m in re.finditer(r'<node [^>]*>', xml):
    n = m.group(0)
    if 'resource-id="id.hananote.app:id/note_list"' in n:
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        print(*b.groups()); break
PY
}
hitung_memuat() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml $OUT/ui-gulir.xml >/dev/null 2>&1
  python3 - $OUT/ui-gulir.xml <<'PY'
import re, sys
xml = open(sys.argv[1], encoding='utf-8', errors='ignore').read()
memuat = len(re.findall(r'text="(Loading…|Loading\.\.\.|Memuat…|Memuat\.\.\.)"', xml))
gambar = len(re.findall(r'resource-id="id.hananote.app:id/strip_image"', xml))
kosong = len(re.findall(r'resource-id="id.hananote.app:id/strip_loading"', xml))
print(f"memuat={memuat} lajur={gambar} pengganti={kosong}")
PY
}

adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 10
# PDF hasil pindaian (tiap halaman gambar besar), seperti buku yang dipindai: berat digambar.
python3 -m pip install --quiet --break-system-packages pillow >/dev/null 2>&1 || true
python3 - <<'PY'
from PIL import Image, ImageDraw, ImageFilter
import random
random.seed(3)
pages = []
for k in range(15):
    im = Image.new("L", (1650, 2340), 238)
    d = ImageDraw.Draw(im)
    for y in range(160, 2200, 46):
        x = 140
        while x < 1500:
            w = random.randint(30, 140)
            d.rectangle((x, y, x + w, y + 22), fill=random.randint(20, 70))
            x += w + random.randint(14, 30)
    d.text((780, 2260), f"- {k + 1} -", fill=0)
    im = im.filter(ImageFilter.GaussianBlur(0.6))
    noise = Image.effect_noise((1650, 2340), 18)
    im = Image.blend(im, noise, 0.12).convert("RGB")
    pages.append(im)
pages[0].save("/tmp/panjang.pdf", save_all=True, append_images=pages[1:], quality=88, resolution=200)
PY
ls -la /tmp/panjang.pdf | tee -a $OUT/hasil.txt
adb push /tmp/panjang.pdf /data/local/tmp/panjang.pdf >/dev/null
adb shell "cat /data/local/tmp/panjang.pdf | run-as $PKG sh -c 'cat > files/panjang.pdf'"
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE --es uji_pdf panjang.pdf >/dev/null 2>&1
sleep 10
NID=$(idbaru 0)
echo "catatan PDF: $NID" | tee -a $OUT/hasil.txt
balik 2
adb shell am start -n $PKG/id.hananote.MainActivity --es uji_widget $NID >/dev/null 2>&1
sleep 5
lihat dialog-pasang
tap_node "Add to home screen" 4 || tap_node "ADD TO HOME SCREEN" 4 || tap_node "Add automatically" 4 || tap_node "ADD AUTOMATICALLY" 4 || tap_node "Add" 4
sleep 4
echo "widget: $(baca widget-ok.txt)" | tee -a $OUT/hasil.txt
adb shell input keyevent KEYCODE_HOME; sleep 4
adb shell input keyevent KEYCODE_HOME; sleep 25
B=$(daftar_widget)
# Peluncur bisa menaruh widget di halaman layar utama berikutnya: geser ke kiri sampai ketemu.
for k in 1 2 3; do
  [ -n "$B" ] && break
  adb shell input swipe $((W*85/100)) $((H/2)) $((W*15/100)) $((H/2)) 300; sleep 4
  B=$(daftar_widget)
done
sleep 3
lihat widget-awal
echo "daftar widget: $B" | tee -a $OUT/hasil.txt
if [ -n "$B" ]; then
  set -- $B
  X=$(( ($1 + $3) / 2 )); Y1=$(( $2 + ($4 - $2) * 85 / 100 )); Y2=$(( $2 + ($4 - $2) * 15 / 100 ))
  # Rekam layar selama digulir cepat (untuk melihat butir "Loading…"/tersentak).
  adb shell "screenrecord --time-limit 12 --size 1280x900 /sdcard/gulir.mp4" >/dev/null 2>&1 &
  REC=$!
  sleep 1
  for k in 1 2 3 4 5 6 7 8 9 10; do adb shell input swipe $X $Y1 $X $Y2 150; sleep 0.4; done
  wait $REC
  adb pull /sdcard/gulir.mp4 $OUT/gulir.mp4 >/dev/null 2>&1
  echo "sesudah gulir: $(hitung_memuat)" | tee -a $OUT/hasil.txt
  lihat widget-sesudah-gulir
  # Gulir balik ke atas, lalu sekali lagi ke bawah (dari cache).
  for k in 1 2 3 4 5 6 7 8; do adb shell input swipe $X $Y2 $X $Y1 120; done
  sleep 2
  for k in 1 2 3 4; do
    adb shell input swipe $X $Y1 $X $Y2 120
    echo "gulir ulang $k: $(hitung_memuat)" | tee -a $OUT/hasil.txt
  done
  lihat widget-gulir-ulang
fi
adb shell "run-as $PKG ls cache/widget-lajur/$NID" < /dev/null | head -30 | tee -a $OUT/hasil.txt
adb shell "run-as $PKG du -sh cache/widget-lajur" < /dev/null | tee -a $OUT/hasil.txt
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime|Widget|widget" -A3 | tail -60 > $OUT/logcat.txt
adb logcat -d -s WInoteWidget:D > $OUT/waktu.txt
echo selesai

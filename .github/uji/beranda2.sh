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
python3 - <<'PY'
from PIL import Image, ImageDraw
w, h = 1200, 800
im = Image.new('RGB', (w, h)); d = ImageDraw.Draw(im)
for y in range(h):
    t = y / h
    d.line([(0, y), (w, y)], fill=(int(250 - 60 * t), int(170 + 40 * t), int(90 + 60 * t)))
d.ellipse([820, 120, 1000, 300], fill=(255, 240, 180))
d.polygon([(0, 560), (300, 360), (600, 540), (900, 380), (1200, 570), (1200, 800), (0, 800)], fill=(60, 110, 70))
im.save('/tmp/kepala.jpg', quality=90)
PY
uji_hp() {
  adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 9
  lihat "$1-beranda"
  tap_node "Tampilan daftar" 2
  lihat "$1-daftar"
  tap_node "Tampilan kisi" 2
  # Tekan lama sapaan
  read L T R B < <(find_bounds "Sapaan, tahan lama untuk mengubah")
  if [ -n "$L" ]; then adb shell input swipe $(( (L+R)/2 )) $(( (T+B)/2 )) $(( (L+R)/2 )) $(( (T+B)/2 )) 900; sleep 2; fi
  lihat "$1-ubah-sapaan"
  adb shell input keyevent 4; sleep 1
  adb shell input keyevent 4; sleep 1
}
# ---- buat 4 buku tambahan lewat data uji: cukup pakai Buku baru beberapa kali ----
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 9
for nm in Resep Kerja Kuliah Liburan; do
  tap_node "Buku Baru" 2
  adb shell input text "$nm"; sleep 1
  tap_node "Buat buku" 3
  for k in 1 2 3; do find_node "Koleksi Buku" | grep -q . && break; adb shell input keyevent 4; sleep 2; done
done
lihat setelah-buat-buku
uji_hp tablet
# ---- isi sapaan sendiri ----
read L T R B < <(find_bounds "Sapaan, tahan lama untuk mengubah")
adb shell input swipe $(( (L+R)/2 )) $(( (T+B)/2 )) $(( (L+R)/2 )) $(( (T+B)/2 )) 900; sleep 2
adb shell input text "Halo%sMas%sWildan"; sleep 1
tap_node "Simpan" 2
lihat tablet-sapaan-baru
# ---- palet warna ----
tap_node "Lainnya" 2
tap_node "Tampilan aplikasi" 3
tap_node "Bebas" 2
lihat tablet-palet
read L T R B < <(find_bounds "Palet warna, sentuh atau geser untuk memilih")
if [ -n "$L" ]; then adb shell input swipe $(( L + (R-L)/5 )) $(( T + (B-T)/4 )) $(( L + (R-L)*4/5 )) $(( T + (B-T)/3 )) 600; sleep 2; fi
read L T R B < <(find_bounds "Pita corak warna, geser untuk memilih")
if [ -n "$L" ]; then adb shell input tap $(( L + (R-L)*55/100 )) $(( (T+B)/2 )); sleep 2; fi
lihat tablet-palet-digeser
tap_node "Selesai" 2
lihat tablet-warna-baru
# ---- latar kepala dari foto (pasang lewat preferensi) ----
adb push /tmp/kepala.jpg /data/local/tmp/kepala_uji.jpg >/dev/null
adb shell "run-as $PKG cp /data/local/tmp/kepala_uji.jpg files/kepala_uji.jpg"
adb shell am force-stop $PKG; sleep 2
adb shell "run-as $PKG cat shared_prefs/hana_prefs.xml" > /tmp/prefs.xml
python3 - <<'PY'
s = open('/tmp/prefs.xml').read()
s = s.replace('</map>', '    <string name="kepala_beranda">kepala_uji.jpg</string>\n</map>')
open('/tmp/prefs2.xml', 'w').write(s)
PY
adb push /tmp/prefs2.xml /data/local/tmp/prefs2.xml >/dev/null
adb shell "run-as $PKG cp /data/local/tmp/prefs2.xml shared_prefs/hana_prefs.xml"
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 9
lihat tablet-latar-foto
# ---- layar HP ----
adb shell wm size 1080x2340; adb shell wm density 420; sleep 3
adb shell am force-stop $PKG; sleep 2
uji_hp hp
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1; sleep 10
lihat hp-editor
tap_node "Alat" 2
lihat hp-editor-alat
adb shell wm size reset; adb shell wm density reset
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -80 > $OUT/logcat.txt
echo selesai

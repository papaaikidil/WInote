#!/usr/bin/env bash
# Semua templat berwarna: satu halaman tiap templat, diekspor PDF lalu jadi gambar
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
perintah() { adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_perintah $1" >/dev/null 2>&1; sleep ${2:-4}; }
python3 -m pip install --quiet --break-system-packages pillow pymupdf >/dev/null 2>&1 || python3 -m pip install --quiet pillow pymupdf >/dev/null 2>&1

adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 9
lihat editor-baru
perintah kertas-uji-semua 5
lihat halaman-pertama
NID=$(idbaru 0)
echo "catatan: $NID" | tee -a $OUT/hasil.txt
adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_ekspor_pdf $NID" >/dev/null 2>&1
r=""
for k in $(seq 1 60); do r=$(baca ekspor-selesai.txt); [ -n "$r" ] && break; sleep 2; done
echo "ekspor pdf: ${r:-TIDAK SELESAI}" | tee -a $OUT/hasil.txt
adb exec-out run-as $PKG cat files/ekspor.pdf > $OUT/templat.pdf
ls -la $OUT/templat.pdf | tee -a $OUT/hasil.txt
python3 - <<'PY'
import fitz
from PIL import Image
doc = fitz.open('uji-hasil/templat.pdf')
print('halaman', len(doc))
ims = []
for i, pg in enumerate(doc):
    pix = pg.get_pixmap(dpi=90)
    f = f'uji-hasil/t{i+1:02d}.png'
    pix.save(f)
    ims.append(Image.open(f).convert('RGB'))
cw, ch = 560, 792
for s in range(0, len(ims), 6):
    sheet = Image.new('RGB', (cw * 3, ch * 2), 'white')
    for j, im in enumerate(ims[s:s + 6]):
        im = im.resize((cw, ch))
        sheet.paste(im, ((j % 3) * cw, (j // 3) * ch))
    sheet.save(f'uji-hasil/lembar{s // 6 + 1}.png')
PY
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -60 > $OUT/logcat.txt
echo selesai

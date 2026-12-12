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
idbaru() { baca hana/notes.json | python3 -c "import json,sys; a=sorted(json.load(sys.stdin), key=lambda n: -n['created']); print(a[$1]['id'])"; }
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 9
buka_stiker() { find_node "Stiker" | grep -q . || tap_node "Sisipkan" 2; tap_node "Stiker" 3; }
buka_stiker
lihat paket-dapur
for p in "Jurnal" "Perencana" "Bunga & buku" "Kopi"; do
  tap_node "$p" 3
  lihat "paket-$(echo $p | tr -c 'A-Za-z\n' '_')"
done
tap_node "Dapur" 3
read L T R B < <(find_bounds "Stiker")
echo "stiker pertama: $L $T $R $B" | tee -a $OUT/hasil.txt
adb shell input tap $(( (L+R)/2 )) $(( (T+B)/2 )); sleep 5
lihat stiker-tertempel
NID=$(idbaru 0)
adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_ekspor_pdf $NID" >/dev/null 2>&1
r=""
for k in $(seq 1 40); do r=$(baca ekspor-selesai.txt); [ -n "$r" ] && break; sleep 2; done
echo "ekspor pdf: ${r:-TIDAK SELESAI}" | tee -a $OUT/hasil.txt
adb exec-out run-as $PKG cat files/ekspor.pdf > $OUT/stiker.pdf
ls -la $OUT/stiker.pdf | tee -a $OUT/hasil.txt
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -80 > $OUT/logcat.txt
echo selesai

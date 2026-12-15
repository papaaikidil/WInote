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
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 9
lihat 01-awal
tap_node "Pena" 3 || tap_node "Pensil" 3
lihat 02-menu-alat
tap_node "Gelembung" 3 || echo "GELEMBUNG TIDAK ADA" | tee -a $OUT/hilang.txt
lihat 02b-alat
# Dua goresan bersilangan (huruf "X") dan satu huruf melengkung, di kertas.
adb shell input swipe 800 500 1100 800 500; sleep 1
adb shell input swipe 1100 500 800 800 500; sleep 1
adb shell input swipe 1300 520 1500 520 300; sleep 1
adb shell input swipe 1500 520 1500 820 300; sleep 1
adb shell input swipe 1500 820 1300 820 300; sleep 2
lihat 03-gambar
# Buka panel ketebalan, geser "Isi terlihat" ke ~40%, lalu gambar lagi di atas garis kertas.
tap_node "6,3 mm" 3 || true
read X Y < <(find_node "Keterlihatan isi gelembung")
echo "slider: $X $Y" | tee -a $OUT/hasil.txt
adb shell input swipe $X $Y $(( X - $(dp 60) )) $Y 400; sleep 2
lihat 04-pengaturan
adb shell input keyevent 4; sleep 2
adb shell input swipe 700 900 1000 1250 500; sleep 1
adb shell input swipe 1000 900 700 1250 500; sleep 2
lihat 05-transparan
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -60 > $OUT/logcat.txt
echo selesai

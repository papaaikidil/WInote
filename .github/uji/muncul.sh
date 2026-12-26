#!/usr/bin/env bash
# Rekam munculnya menu dan jendela di Liquid Glass.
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
    if (t and html.unescape(t.group(1)).strip() == want) or (d and html.unescape(d.group(1)) == want):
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

A="$PKG/id.hananote.MainActivity"
# rekam <nama> <x> <y>: rekam 3 detik sambil mengetuk titik itu
rekam() {
  [ -n "$3" ] || { echo "TIDAK KETEMU: $1" | tee -a $OUT/hilang.txt; return 1; }
  adb shell "screenrecord --time-limit 8 --size 1280x900 /sdcard/r.mp4" </dev/null &
  sleep 2; adb shell input tap $2 $3; wait
  adb pull /sdcard/r.mp4 $OUT/$1.mp4 >/dev/null 2>&1
}
adb shell settings put secure immersive_mode_confirmations confirmed
# animasi diperlambat 6x supaya tahap munculnya tertangkap rekaman
for k in animator_duration_scale transition_animation_scale window_animation_scale; do adb shell settings put global $k 6; done
adb shell am start -W -n $A >/dev/null 2>&1; sleep 12
lihat beranda
rekam 1-menu $(find_node "Pengaturan beranda"); sleep 1; lihat menu
rekam 2-jendela-tampilan $(find_node "Tampilan beranda"); sleep 1; lihat jendela-tampilan
adb shell input keyevent 4; sleep 2
tap_node "Pengaturan beranda" 3
rekam 3-jendela-sampah $(find_node "Sampah"); sleep 1; lihat jendela-sampah
adb shell input keyevent 4; sleep 2
tap_node "Tambah" 3; lihat menu-tambah
rekam 4-jendela-tambah $(find_node "Catatan baru"); sleep 1; lihat jendela-tambah
adb shell input keyevent 4; sleep 2; adb shell input keyevent 4; sleep 2
adb shell am start -W -n $A -a id.hananote.action.NEW_NOTE >/dev/null 2>&1; sleep 8
tap_node "Buat" 7; lihat editor
rekam 5-menu-editor $(find_node "Pilihan lain"); sleep 1; lihat menu-editor
for k in animator_duration_scale transition_animation_scale window_animation_scale; do adb shell settings put global $k 1; done
adb logcat -d | grep -E "FATAL EXCEPTION" -A20 | tail -60 > $OUT/logcat.txt
echo selesai

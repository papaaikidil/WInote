#!/usr/bin/env bash
# Saklar Jari di bilah judul dan Cari di menu titik tiga.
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
coret() { adb shell input swipe $((W*3/10)) $((H*$1/100)) $((W*7/10)) $((H*$1/100)) 400; sleep 2; }
uji() { # $1 = nama
  adb shell am start -W -n $A -a id.hananote.action.NEW_NOTE >/dev/null 2>&1; sleep 10
  tap_node "Buat" 6
  lihat $1-awal
  coret 55; lihat $1-jari-nyala-coret
  tap_node "Jari menulis: nyala" 1; shot $1-pesan-mati; sleep 3
  coret 65; lihat $1-jari-mati-coret
  tap_node "Jari menulis: mati" 3; lihat $1-nyala-lagi
  tap_node "Pilihan lain" 3; lihat $1-menu
  tap_node "Cari di catatan" 3; lihat $1-cari
  tap_node "Tutup pencarian" 3
  tap_node "Alat" 3; lihat $1-alat
  balik 2
  tap_node "Layar penuh untuk menulis" 3; lihat $1-penuh
  tap_node "Jari menulis: nyala" 3; lihat $1-penuh-jari-mati
  tap_node "Jari menulis: mati" 2
  tap_node "Keluar dari layar penuh" 3
}
adb shell am start -W -n $A >/dev/null 2>&1; sleep 10
uji tablet
adb shell am force-stop $PKG
adb shell wm size 1080x2340; adb shell wm density 420; sleep 4
W=1080; H=2340; DEN=420
uji hp
adb shell wm size reset; adb shell wm density reset
adb logcat -d | grep -iE "FATAL|AndroidRuntime: java" | tail -40 > $OUT/logcat.txt
echo selesai

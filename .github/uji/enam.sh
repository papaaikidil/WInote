#!/usr/bin/env bash
# Enam perbaikan 0.1.278 di tata letak HP.
set -x
PKG=id.hananote.app
OUT=uji-hasil
mkdir -p $OUT
adb install -r app/build/outputs/apk/debug/app-debug.apk || { echo "PASANG GAGAL"; exit 1; }
sleep 30
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1
adb shell settings put global hide_error_dialogs 1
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
perintah() { adb shell "am start -n $A --es uji_perintah $1" >/dev/null 2>&1; sleep ${2:-4}; }
cepat() { n=$((n+1)); local nm="$OUT/$(printf %02d $n)-$3.png"; adb shell "$1; sleep $2; screencap -p /sdcard/c.png" </dev/null; adb pull /sdcard/c.png "$nm" >/dev/null 2>&1; }
adb shell wm size 1080x2340; adb shell wm density 420; sleep 4
W=1080; H=2340; DEN=420
adb shell am start -W -n $A >/dev/null 2>&1; sleep 10
adb shell am start -W -n $A -a id.hananote.action.NEW_NOTE >/dev/null 2>&1; sleep 10
tap_node "Buat" 6
tap_node "Sisipkan" 2
# menulis satu coretan, matikan jari, lalu tahan tekan coretannya
adb shell input swipe 300 1100 760 1100 500; sleep 2
tap_node "Jari menulis: nyala" 3
adb shell input swipe 530 1100 530 1100 1500; sleep 2
lihat menu-tahan
adb shell input tap 540 1750; sleep 2
tap_node "Tambah halaman" 4
tap_node "Halaman sebelumnya" 4
# posisi halaman: geser kertas, maju, lalu mundur
adb shell input swipe 540 1500 540 1100 600; sleep 3
lihat hal1-digeser
tap_node "Halaman berikutnya" 4
lihat hal2
tap_node "Halaman sebelumnya" 4
lihat hal1-lagi
# mode baca: balikan maju dan mundur
tap_node "Pilihan lain" 2
tap_node "Mode baca" 4
lihat baca
P=$(find_node "Halaman berikutnya"); Q=$(find_node "Halaman sebelumnya")
cepat "input tap $P" 0.15 balik-maju-awal
sleep 2
cepat "input tap $Q" 0.15 balik-mundur-awal
sleep 2
cepat "input tap $P" 0.35 balik-maju-tengah
sleep 2
cepat "input swipe 200 1200 760 1200 2500 & sleep 1.4" 0 seret-mundur
sleep 3
lihat baca-setelah
# papan tulis, lalu layar penuh
tap_node "Papan tulis" 5
lihat papan-tulis
tap_node "Selesai" 3
tap_node "Keluar dari mode baca" 3
tap_node "Layar penuh untuk menulis" 3
tap_node "Got it" 2
lihat penuh-tulis
# presentasi mind map
tap_node "Keluar dari layar penuh" 3
adb shell am start -W -n $A -a id.hananote.action.NEW_NOTE >/dev/null 2>&1; sleep 10
tap_node "Buat" 6
perintah mindmap 5
perintah pilih-mindmap 3
lihat mindmap-terpilih
adb shell input tap 996 1290; sleep 2
[ -z "$(find_node Presentasikan)" ] && { lihat mindmap-pilihan; }
tap_node "Presentasikan" 5
adb shell input tap 540 90; sleep 2
lihat mindmap-menu
adb shell input keyevent KEYCODE_ESCAPE; sleep 2
adb shell wm size reset; adb shell wm density reset
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -80 > $OUT/logcat.txt
echo selesai

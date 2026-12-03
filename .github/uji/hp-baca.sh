#!/usr/bin/env bash
# Uji bilah Mode baca di HP: layar emulator jadi ukuran HP (411dp dan 360dp), masuk Mode baca lalu layar penuh;
# bilah atas harus ramping satu baris (tidak ada tulisan turun per huruf). Terakhir dicek juga di layar tablet.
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
n=0
DEN=420; W=1080; H=2400
dp() { echo $(( $1 * DEN / 160 )); }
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
adb shell settings put secure immersive_mode_confirmations confirmed
# Batas bilah Mode baca (ikon "Tandai bacaan terakhir di sini" ada di dalamnya) dicatat ke layar.txt.
catat() {
  local b; b=$(find_bounds "Tandai bacaan terakhir di sini"); echo "$1 tandai: $b" | tee -a $OUT/layar.txt
  b=$(find_bounds "Sunting"); echo "$1 sunting: $b" | tee -a $OUT/layar.txt
}
buka() {
  adb shell am force-stop $PKG; sleep 2
  for k in 1 2 3; do
    adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE 2>&1 | tee -a $OUT/start.txt | grep -q "Status: ok" && break
    sleep 10
  done
  sleep 12
}
for ukuran in "1080x2400 420 hp411" "1080x2400 480 hp360" "reset reset tablet"; do
  set -- $ukuran
  adb shell wm size $1; adb shell wm density $2; sleep 6
  SIZE=$(adb shell wm size | tail -1 | sed 's/.*: //' | tr -d '\r'); W=${SIZE%x*}; H=${SIZE#*x}
  DEN=$(adb shell wm density | tail -1 | sed 's/.*: //' | tr -d '\r')
  echo "== $3: layar $W x $H, density $DEN" | tee -a $OUT/layar.txt
  buka
  if [ "$3" = tablet ]; then
    tap_node "Mode baca (hanya membaca)" 3 || true
  else
    tap_node "Pilihan lain" 2 && tap_node "Mode baca" 3
  fi
  lihat "$3-baca"; catat "$3 baca"
  tap_node "Layar penuh untuk membaca" 4 || true
  lihat "$3-baca-penuh"; catat "$3 penuh"
  # Tombol di bilah tetap bisa dipakai: tandai bacaan, lalu kembali menyunting.
  tap_node "Tandai bacaan terakhir di sini" 2 || true
  lihat "$3-tandai"
  tap_node "Sunting" 3 || true
  lihat "$3-sunting"
done
adb logcat -d | grep -E "FATAL EXCEPTION" -A25 | tail -60 > $OUT/logcat.txt
echo selesai

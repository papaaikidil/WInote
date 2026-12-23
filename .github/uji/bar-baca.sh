#!/bin/bash
# Bar kemajuan baca gaya kaca, dan pilihan gaya "Kaca" dihapus.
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
python3 -m pip install --quiet --break-system-packages pillow >/dev/null 2>&1 || python3 -m pip install --quiet pillow >/dev/null 2>&1
perintah() { adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_perintah $1" >/dev/null 2>&1; sleep ${2:-4}; }
prefs_tulis() { # tambahkan baris ke shared_prefs (aplikasi dihentikan dulu)
  adb shell am force-stop $PKG; sleep 1
  adb shell "run-as $PKG cat shared_prefs/hana_prefs.xml" < /dev/null > /tmp/prefs.xml
  python3 - "$1" <<'PY'
import sys
s = open('/tmp/prefs.xml').read()
s = s.replace('</map>', sys.argv[1].replace('\\n', '\n') + '\n</map>')
open('/tmp/prefs2.xml', 'w').write(s)
PY
  adb push /tmp/prefs2.xml /data/local/tmp/prefs2.xml >/dev/null
  adb shell "run-as $PKG cp /data/local/tmp/prefs2.xml shared_prefs/hana_prefs.xml" < /dev/null
}
mulai() { adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep ${1:-8}; }
cari_re() {
  adb shell uiautomator dump /sdcard/ui.xml >> "$OUT/dump-log.txt" 2>&1
  adb pull /sdcard/ui.xml "$OUT/ui-last.xml" >/dev/null 2>&1
  python3 - "$1" "${2:-awal}" "$OUT/ui-last.xml" <<'PY'
import re, sys, html
pat, which, path = re.compile(sys.argv[1]), sys.argv[2], sys.argv[3]
xml = open(path, encoding='utf-8', errors='ignore').read()
hits = []
for m in re.finditer(r'<node [^>]*>', xml):
    n = m.group(0)
    t = re.search(r' text="([^"]*)"', n); d = re.search(r'content-desc="([^"]*)"', n)
    s = [html.unescape(x.group(1)) for x in (t, d) if x and x.group(1)]
    if any(pat.search(v) for v in s):
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if b:
            l, tp, r, bt = map(int, b.groups()); hits.append(((tp + bt) // 2, (l + r) // 2))
if hits:
    hits.sort()
    if which == 'awal': y, x = hits[0]
    elif which == 'akhir': y, x = hits[-1]
    else:
        k = int(which)
        if k >= len(hits): sys.exit(0)
        y, x = hits[k]
    print(x, y)
PY
}
ketuk_re() {
  local p; p=$(cari_re "$1" "${2:-awal}")
  if [ -z "$p" ]; then echo "TIDAK KETEMU: $1 ($2)" | tee -a $OUT/hilang.txt; return 1; fi
  adb shell input tap $p; sleep ${3:-2}
}
# sendevent perlu akses root ke /dev/input (citra google_apis mengizinkan adb root).
adb root; sleep 6; adb wait-for-device; sleep 4
adb shell id
# Perangkat sentuh emulator (multi-sentuh) untuk sendevent.
adb shell getevent -pl > $OUT/getevent.txt 2>&1
read TSDEV TSMX TSMY < <(python3 - $OUT/getevent.txt <<'PY'
import re, sys
txt = open(sys.argv[1], errors='ignore').read()
found = []
for blk in re.split(r'\nadd device \d+: ', '\n' + txt):
    m = re.match(r'(/dev/input/event\d+)', blk)
    if not m or 'ABS_MT_POSITION_X' not in blk:
        continue
    mx = re.search(r'ABS_MT_POSITION_X\s*:.*?max (\d+)', blk)
    my = re.search(r'ABS_MT_POSITION_Y\s*:.*?max (\d+)', blk)
    nm = re.search(r'name:\s*"([^"]*)"', blk)
    found.append((nm.group(1) if nm else '', m.group(1), mx.group(1), my.group(1)))
# Layar utama emulator = virtio_input_multi_touch_1 (yang lain untuk layar tambahan).
pick = [f for f in found if f[0].endswith('_1')] or found
if pick:
    print(*pick[0][1:])
PY
)
echo "sentuh: $TSDEV $TSMX $TSMY" | tee $OUT/sentuh.txt
gerak() {
  (cd /tmp && python3 $OLDPWD/.github/uji/gerak.py $TSDEV $TSMX $TSMY $W $H $DEN "$@")
  adb shell rm -rf /data/local/tmp/g
  adb push /tmp/g /data/local/tmp/ >/dev/null 2>&1
  adb shell sh /data/local/tmp/g/run.sh
  sleep 1.5
}
for k in $(seq 1 60); do adb shell service check activity 2>/dev/null | grep -q "found" && break; sleep 3; done
ketik() { local s="$1"; for ((i=0; i<${#s}; i++)); do adb shell input text "${s:$i:1}"; sleep 0.4; done; }
ADB_BIN=$(type -P adb); adb() { timeout 40 "$ADB_BIN" "$@"; }
( command adb logcat -v time > $OUT/logcat-semua.txt 2>&1 & )
mulai 12
lihat beranda
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1; sleep 6
tap_node "Buat" 7; adb shell input swipe $((W*30/100)) $((H*45/100)) $((W*60/100)) $((H*55/100)) 800; sleep 2
P=$(cari_re "^(Tambah halaman|Halaman baru.*)$" akhir); [ -n "$P" ] && adb shell input tap $P; sleep 3
balik 4
set -- $(cari_re "^Catatan [0-9]+ .*" awal); [ -z "$1" ] && set -- $(find_node "Buka catatan cepat")
[ -n "$1" ] && adb shell input swipe $1 $2 $1 $2 1200; sleep 3
ketuk_re "^Buku Pertama$" akhir 4
ketuk_re "^Buku Pertama$" awal 4; lihat di-buku
set -- $(cari_re "^Catatan [0-9]+ .*" awal)
[ -n "$1" ] && adb shell input swipe $1 $2 $1 $2 1200; sleep 3; lihat menu-catatan
tap_node "Tandai sebagai buku bacaan" 4; lihat belum-dibaca
P=$(cari_re "^Catatan [0-9]+ [A-Za-z]+$" awal); adb shell input tap $P; sleep 7; [ -z "$(find_node 'Mode baca (hanya membaca)')" ] && { set -- $(cari_re "^Catatan [0-9]+ .*" awal); adb shell input tap $1 $2; sleep 7; }
lihat buka; tap_node "Mode baca (hanya membaca)" 5; lihat baca; P=$(cari_re "^Halaman sebelumnya$" akhir); if [ -n "$P" ]; then adb shell input tap $P; else adb shell input swipe $((W*30/100)) $((H*60/100)) $((W*75/100)) $((H*60/100)) 250; fi; sleep 5; lihat baca1
sleep 3; adb shell am force-stop $PKG; sleep 2; mulai 10; ketuk_re "^Buku Pertama$" awal 5; lihat sudah-dibaca
tap_node "Pilihan buku" 3; tap_node "Tampilan daftar catatan" 4; lihat panel
adb shell input swipe $((W/2)) $((H*85/100)) $((W/2)) $((H*65/100)) 600; sleep 2; lihat panel-geser
tap_node "Gradasi Laut" 3; lihat laut
adb shell input swipe $((W/2)) $((H*85/100)) $((W/2)) $((H*55/100)) 600; sleep 2; lihat panel-bawah
tap_node "Selesai" 3; adb shell am force-stop $PKG; sleep 2; mulai 10
P=$(cari_re "^(Pengaturan|Pengaturan beranda|Tampilan beranda|Pengaturan tampilan)$" akhir); [ -n "$P" ] && adb shell input tap $P; sleep 3; tap_node "Tampilan beranda" 4; lihat pengaturan
for i in 1 2 3; do adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*35/100)) 600; sleep 1; lihat gulir$i; [ -n "$(find_node 'Tampilan lama')" ] && break; done
adb logcat -d | grep -iE "FATAL|AndroidRuntime: java" | tail -40 > $OUT/logcat.txt
echo selesai

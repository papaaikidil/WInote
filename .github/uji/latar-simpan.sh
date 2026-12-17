#!/bin/bash
# Latar tersimpan: isi awal dari latar yang dipakai, pakai ulang (latar rak dan foto kepala), hapus.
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
ADB_BIN=$(type -P adb); adb() { timeout 40 "$ADB_BIN" "$@"; }
( command adb logcat -v time > $OUT/logcat-semua.txt 2>&1 & )
mulai 10
tap_node "Buku Baru" 2
adb shell input text "Resep"; sleep 1
tap_node "Buat buku" 3
adb shell am force-stop $PKG; sleep 1
adb push .github/uji/latar-uji.jpg /data/local/tmp/bg_uji.jpg >/dev/null
adb shell "run-as $PKG mkdir -p files/hana/covers" < /dev/null
adb shell "run-as $PKG cp /data/local/tmp/bg_uji.jpg files/hana/covers/bg_uji.jpg" < /dev/null
prefs_tulis '    <boolean name="theme_liquid" value="true" />\n    <string name="theme_accent">DAUN</string>\n    <string name="theme_liquid_tint">BENING</string>\n    <string name="latar_rak">i:bg_uji.jpg|0</string>'
adb shell wm size 1080x2340; adb shell wm density 420; sleep 4
W=1080; H=2340; DEN=420
galeri() { adb shell "run-as $PKG ls -l files/hana/galeri_latar" < /dev/null > "$OUT/galeri-$1.txt" 2>&1; }
mulai 10
lihat beranda
tap_node "Lainnya" 3 && tap_node "Tampilan beranda" 3 && { sleep 2
  tap_node "  Ganti latar rak…" 3 || ketuk_re "Ganti latar rak" awal 3; sleep 2; lihat latar-rak-dialog; galeri awal
  tap_node "Foto latar tersimpan" 3 && { sleep 2; lihat atur-posisi; tap_node "Pakai" 4; sleep 2; lihat latar-rak-dipakai; }
  ketuk_re "^Pakai$" akhir 4; sleep 2; lihat tampilan-beranda-lagi
  ketuk_re "Ganti foto kepala" awal 3 && { sleep 2; lihat foto-kepala-dialog
    tap_node "Foto latar tersimpan" 4 && { sleep 3; lihat atur-kepala; tap_node "Terapkan" 5; sleep 3; lihat sesudah-kepala; }; }
  ketuk_re "Ganti latar rak" awal 3 && { sleep 2; lihat latar-rak-lagi
    tap_node "Hapus" 2 && { sleep 1; lihat mode-hapus; tap_node "Foto latar tersimpan" 2; sleep 2; lihat sesudah-hapus; galeri sesudah-hapus; }
    tap_node "Batal" 2; }
  balik 2; }
lihat beranda-akhir
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1; sleep 10
tap_node "Pilihan lain" 3 && { sleep 1; tap_node "Tampilan layar menulis" 3 && { sleep 2
  ketuk_re "Ganti latar layar menulis" awal 3 && { sleep 2; lihat latar-editor; tap_node "Batal" 2; }; }; }
adb shell "run-as $PKG cat shared_prefs/hana_prefs.xml" < /dev/null | grep -E 'latar_rak|kepala_beranda|galeri' > $OUT/prefs.txt
adb shell wm size reset; adb shell wm density reset
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A25 | tail -100 > $OUT/logcat.txt
echo selesai

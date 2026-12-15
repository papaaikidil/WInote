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
baca() { adb exec-out run-as $PKG cat files/$1 2>/dev/null; }
# Pusat node ke-N (mulai 1) yang content-desc-nya persis $1.
nth_desc() {
  adb shell uiautomator dump /sdcard/ui.xml >> "$OUT/dump-log.txt" 2>&1
  adb pull /sdcard/ui.xml "$OUT/ui-last.xml" >/dev/null 2>&1
  python3 - "$1" "$2" "$OUT/ui-last.xml" <<'PY'
import re, sys, html
want, k, path = sys.argv[1], int(sys.argv[2]), sys.argv[3]
xml = open(path, encoding='utf-8', errors='ignore').read()
hits = []
for m in re.finditer(r'<node [^>]*>', xml):
    n = m.group(0); d = re.search(r'content-desc="([^"]*)"', n)
    if d and html.unescape(d.group(1)) == want:
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if b:
            l, t, r, bb = map(int, b.groups()); hits.append(((l + r) // 2, (t + bb) // 2))
if len(hits) >= k: print(*hits[k - 1])
PY
}
tap_desc() { local p; p=$(nth_desc "$1" "${2:-1}"); if [ -z "$p" ]; then echo "TIDAK KETEMU: $1 #${2:-1}" | tee -a $OUT/hilang.txt; return 1; fi; adb shell input tap $p; sleep ${3:-3}; }
hold_desc() { local p; p=$(nth_desc "$1" "${2:-1}"); if [ -z "$p" ]; then echo "TIDAK KETEMU (tahan): $1 #${2:-1}" | tee -a $OUT/hilang.txt; return 1; fi; set -- $p; adb shell input swipe $1 $2 $1 $2 900; sleep 3; }
# Chip di baris geser: kalau belum kelihatan, geser barisnya ke kiri dulu.
tap_chip() {
  local p; p=$(find_node "$1")
  if [ -z "$p" ]; then
    local q; q=$(find_node "$2")
    if [ -n "$q" ]; then set -- "$1" $q; adb shell input swipe $2 $3 $(( $2 - $(dp 300) )) $3 400; sleep 2; fi
  fi
  tap_node "$1" ${3:-3}
}
buka_stiker() { find_node "Stiker" | grep -q . || tap_node "Sisipkan" 2; tap_node "Stiker" 3; }
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 9
buka_stiker
lihat 01-awal
for p in "Sekolah" "Kata semangat" "Mood & cuaca" "Ramadan & Lebaran"; do
  tap_chip "$p" "Jurnal"
  lihat "02-paket-$(echo $p | tr -c 'A-Za-z\n' '_')"
done
# Tempel stiker pertama Ramadan, lalu buka lagi: tab terakhir dibuka tetap; cek "Terakhir dipakai".
tap_desc "Stiker" 1 5
lihat 03-tertempel
buka_stiker
lihat 04-buka-lagi
tap_node "Terakhir dipakai" 3
lihat 05-terakhir
tap_desc "Stiker" 1 5
buka_stiker
tap_node "Sering dipakai" 3
lihat 06-sering
echo "riwayat: $(baca ../shared_prefs/hana_prefs.xml | grep -o 'stiker_pakai[^<]*' | head -c 300)" | tee -a $OUT/hasil.txt
# Tema sendiri: buat, isi dari koleksi bawaan (tekan lama), lihat isinya.
tap_node "Tema baru" 3
adb shell input text "Favoritku"; sleep 2
lihat 07-nama-tema
tap_node "Buat" 3
lihat 08-tema-kosong
tap_chip "Pita & label" "Stiker saya"
hold_desc "Stiker" 2
lihat 09-aksi-stiker
tap_node "Favoritku" 3
lihat 10-sudah-masuk
tap_chip "Favoritku" "Pita & label"
lihat 11-isi-tema
echo "tema: $(baca ../shared_prefs/hana_prefs.xml | grep -o 'tema_stiker[^<]*' | head -c 300)" | tee -a $OUT/hasil.txt
adb exec-out run-as $PKG ls files/hana/stickers 2>/dev/null | tee -a $OUT/hasil.txt
tap_desc "Stiker" 1 5
lihat 12-tempel-dari-tema
buka_stiker
tap_node "Hapus tema" 3
lihat 13-konfirmasi-hapus
tap_node "Hapus" 3
lihat 14-sesudah-hapus
balik
# Tampilan HP
adb shell wm size 1080x2340; adb shell wm density 420; sleep 4
buka_stiker
lihat 15-hp-dialog
tap_chip "Ramadan & Lebaran" "Kopi"
lihat 16-hp-ramadan
adb shell wm size reset; adb shell wm density reset
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -80 > $OUT/logcat.txt
echo selesai

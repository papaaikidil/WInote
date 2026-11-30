#!/usr/bin/env bash
# Audit tampilan di layar HP: layar emulator diubah jadi 1080 x 2400 (420 dpi, ukuran HP biasa), lalu layar-layar
# utama catatan dan gambar dipotret beserta pohon tampilannya (untuk dicek tombol terpotong / terlalu kecil).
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
adb shell wm size 1080x2400
adb shell wm density 420
sleep 5
adb logcat -c
SIZE=$(adb shell wm size | tail -1 | sed 's/.*: //' | tr -d '\r')
W=${SIZE%x*}; H=${SIZE#*x}
DEN=$(adb shell wm density | tail -1 | sed 's/.*: //' | tr -d '\r')
echo "layar $W x $H, density $DEN" | tee $OUT/layar.txt
dp() { echo $(( $1 * DEN / 160 )); }
n=0
shot() { n=$((n+1)); adb exec-out screencap -p > "$OUT/$(printf %02d $n)-$1.png"; }
# Potret + pohon tampilan.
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
python3 -m pip install --quiet --break-system-packages pillow >/dev/null 2>&1 || python3 -m pip install --quiet pillow >/dev/null 2>&1

adb shell settings put secure immersive_mode_confirmations confirmed
cari_tabel() {
  adb exec-out screencap -p > /tmp/t.png
  read TX0 TY0 TX1 TY1 < <(python3 - <<'PY'
from PIL import Image
im = Image.open('/tmp/t.png').convert('RGB'); W, H = im.size; px = im.load()
def gray(p): return abs(p[0] - 90) < 16 and abs(p[1] - 96) < 16 and abs(p[2] - 112) < 16
rows = []
for y in range(int(H * 0.10), int(H * 0.92)):
    xs = [x for x in range(0, W, 2) if gray(px[x, y])]
    if len(xs) > W * 0.15:
        rows.append((y, min(xs), max(xs)))
print(*(min(r[1] for r in rows), rows[0][0], max(r[2] for r in rows), rows[-1][0]) if rows else (0, 0, 0, 0))
PY
)
  echo "tabel: $TX0 $TY0 $TX1 $TY1" | tee -a $OUT/layar.txt
}
# ---------- Editor catatan baru ----------
for k in 1 2 3; do
  adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE 2>&1 | tee -a $OUT/start.txt | grep -q "Status: ok" && break
  sleep 10
done
sleep 12
lihat editor
find_node "Tabel" | grep -q . || tap_node "Tampilkan Sisipkan" 2 || tap_node "Sisipkan" 2
lihat grup-sisipkan
tap_node "Tampilkan Alat" 2 || tap_node "Alat" 2
lihat grup-alat
tap_node "Tampilkan Halaman" 2 || tap_node "Halaman" 2
lihat grup-halaman
tap_node "Tampilkan PDF" 2 || tap_node "PDF" 2
lihat grup-pdf
tap_node "Sembunyikan PDF" 2 || tap_node "PDF" 2
lihat grup-tutup
# Dok: alat tulis
adb shell input swipe $((W*20/100)) $((H*45/100)) $((W*70/100)) $((H*50/100)) 400; sleep 1
tap_node "Alat tulis: Pena" 2 && lihat daftar-alat-tulis
tap_node "Pensil" 2 && lihat pensil-dipilih
adb shell input swipe $((W*20/100)) $((H*52/100)) $((W*70/100)) $((H*55/100)) 400; sleep 1
tap_node "Stabilo" 2 && lihat stabilo
tap_node "Pilihan lain" 2 && lihat menu-lain
tap_node "Daftar isi" 3 && { lihat daftar-isi; balik; }
# ---------- Tabel di mode teks ----------
find_node "Tabel" | grep -q . || tap_node "Tampilkan Sisipkan" 2
tap_node "Tabel" 2 && lihat dialog-tabel
tap_node "Sisipkan" 3 || true
tap_node "Mode teks" 2 || true
lihat tabel-mode-teks
cari_tabel
if [ "$TX1" -gt 0 ]; then
  adb shell input tap $(( TX0 + (TX1 - TX0) / 6 )) $(( TY0 + (TY1 - TY0) / 8 )); sleep 3
  adb shell input text "Nama"; sleep 1
  lihat sel-tabel
  cari_tabel
  if [ "$TX1" -gt 0 ]; then
    adb shell input swipe $(( TX0 + (TX1 - TX0) / 6 )) $(( TY0 + (TY1 - TY0) * 3 / 8 )) $(( TX0 + (TX1 - TX0) * 3 / 6 )) $(( TY0 + (TY1 - TY0) * 5 / 8 )) 900; sleep 2
    lihat sel-dipilih
  fi
  balik 2
fi
lihat sesudah-tabel
# ---------- Mendatar ----------
adb shell settings put system user_rotation 1
sleep 5
lihat editor-mendatar
adb shell settings put system user_rotation 0
sleep 4
# ---------- Aplikasi gambar: galeri, kanvas baru, ruang gambar ----------
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/id.goresan.DrawActivity >/dev/null 2>&1
sleep 12
lihat galeri
tap_node "Kanvas baru" 3 && { lihat kanvas-baru; balik; }
adb shell am force-stop $PKG
for k in 1 2 3; do
  adb shell am start -W -n $PKG/id.goresan.DrawActivity --ez uji_buat true --es uji_warna 2C6BD8 2>&1 | tee -a $OUT/start.txt | grep -q "Status: ok" && break
  sleep 10
done
sleep 12
adb shell input swipe $((W*30/100)) $((H*45/100)) $((W*70/100)) $((H*50/100)) 400; sleep 1
lihat gambar
tap_node "Kuas" 3 && tap_node "Kuas" 3 && { lihat gambar-pustaka-kuas; balik; }
tap_node "Layer" 3 && { lihat gambar-layer; balik; }
tap_node "Aksi" 3 && { lihat gambar-aksi; balik; }
adb shell settings put system user_rotation 1
sleep 5
lihat gambar-mendatar
adb shell settings put system user_rotation 0
sleep 3
adb logcat -d | grep -E "FATAL EXCEPTION" -A25 | tail -60 > $OUT/logcat.txt
echo selesai

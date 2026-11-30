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
# Tepi-tepi baris dan kolom tabel di layar (garis abu-abu panjang / tegak).
garis_tabel() {
  adb exec-out screencap -p > /tmp/t.png
  python3 - <<'PY' > /tmp/garis.txt
from PIL import Image
im = Image.open('/tmp/t.png').convert('RGB'); W, H = im.size; px = im.load()
def gray(p): return abs(p[0] - 90) < 16 and abs(p[1] - 96) < 16 and abs(p[2] - 112) < 16
ys = [y for y in range(int(H * 0.10), int(H * 0.92)) if sum(1 for x in range(0, W, 2) if gray(px[x, y])) > W * 0.15 / 2]
rows = []
for y in ys:
    if rows and y - rows[-1][-1] <= 2: rows[-1].append(y)
    else: rows.append([y])
ey = [sum(r) // len(r) for r in rows]
if ey:
    y0, y1 = ey[0], ey[-1]
    xs = [x for x in range(0, W) if sum(1 for y in range(y0, y1, 2) if gray(px[x, y])) > (y1 - y0) * 0.8 / 2]
    cols = []
    for x in xs:
        if cols and x - cols[-1][-1] <= 2: cols[-1].append(x)
        else: cols.append([x])
    ex = [sum(c) // len(c) for c in cols]
else:
    ex = []
print(' '.join(map(str, ey)))
print(' '.join(map(str, ex)))
PY
  EY=($(sed -n 1p /tmp/garis.txt)); EX=($(sed -n 2p /tmp/garis.txt))
  echo "tepi baris: ${EY[*]} | tepi kolom: ${EX[*]}" | tee -a $OUT/layar.txt
}
tengah() { echo $(( (EX[$2] + EX[$2+1]) / 2 )) $(( (EY[$1] + EY[$1+1]) / 2 )); }
# ---------- Tabel di HP: seret antar sel dan pegangan baris ----------
for k in 1 2 3; do
  adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE 2>&1 | tee -a $OUT/start.txt | grep -q "Status: ok" && break
  sleep 10
done
sleep 12
find_node "Tabel" | grep -q . || tap_node "Sisipkan" 2
tap_node "Tabel" 2
tap_node "Sisipkan" 3 || true
tap_node "Mode teks" 2 || true
garis_tabel
if [ ${#EY[@]} -ge 5 ] && [ ${#EX[@]} -ge 4 ]; then
  adb shell input tap $(tengah 0 0); sleep 3
  adb shell input text "Nama"; sleep 1
  garis_tabel
  adb shell input swipe $(tengah 1 0) $(tengah 2 1) 900; sleep 2
  lihat seret-2x2
  # Pegangan baris 4: di kiri tabel, setinggi tengah baris.
  adb shell input tap $(( EX[0] - $(dp 13) )) $(( (EY[3] + EY[4]) / 2 )); sleep 2
  lihat pegangan-baris-4
  # Pegangan kolom 2: di atas tabel.
  adb shell input tap $(( (EX[1] + EX[2]) / 2 )) $(( EY[0] - $(dp 13) )); sleep 2
  lihat pegangan-kolom-2
  balik 2
fi
# ---------- Gambar: panel kuas tegak dan mendatar ----------
adb shell am force-stop $PKG
for k in 1 2 3; do
  adb shell am start -W -n $PKG/id.goresan.DrawActivity --ez uji_buat true --es uji_warna 2C6BD8 2>&1 | tee -a $OUT/start.txt | grep -q "Status: ok" && break
  sleep 10
done
sleep 12
tap_node "Kuas" 3 && { lihat gambar-kuas-tegak; balik; }
adb shell settings put system user_rotation 1
sleep 5
tap_node "Kuas" 3 && { lihat gambar-kuas-mendatar; balik; }
tap_node "Layer" 3 && { lihat gambar-layer-mendatar; balik; }
adb shell settings put system user_rotation 0
sleep 3
adb logcat -d | grep -E "FATAL EXCEPTION" -A25 | tail -60 > $OUT/logcat.txt
echo selesai

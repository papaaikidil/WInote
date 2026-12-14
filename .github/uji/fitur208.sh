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
perintah() { adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_perintah $1" >/dev/null 2>&1; sleep ${2:-4}; }
taruh_berkas() { adb push "$1" /data/local/tmp/_f >/dev/null; adb shell "cat /data/local/tmp/_f | run-as $PKG sh -c 'cat > files/$2'"; }
pin_letak() {
  sleep 1
  adb logcat -d -s WInotePin:D | grep "WInotePin" | tail -1 | sed 's/.*WInotePin: //' > /tmp/pin.txt
  cat /tmp/pin.txt >> $OUT/pin.txt; echo >> $OUT/pin.txt
}
# seret pin ke-$1 (1 awal, 2 akhir) sejauh $2,$3 piksel
seret_pin() {
  read K AX AY AH BX BY BH R < /tmp/pin.txt
  if [ "$1" = 1 ]; then X=$AX; Y=$AY; else X=$BX; Y=$BY; fi
  X=${X%.*}; Y=${Y%.*}; R=${R%.*}
  [ -z "$X" ] || [ "$X" = "NaN" ] && return
  CY=$(( Y + R * 135 / 100 ))
  adb shell input swipe $X $CY $(( X + $2 )) $(( CY + $3 )) 1200; sleep 2
}
tekan_lama_pilihan() {
  read K AX AY AH BX BY BH R < /tmp/pin.txt
  AX=${AX%.*}; BX=${BX%.*}; AY=${AY%.*}; AH=${AH%.*}
  [ -z "$AX" ] || [ "$AX" = "NaN" ] && return
  adb shell input swipe $(( (AX+BX)/2 )) $(( AY - AH/2 )) $(( (AX+BX)/2 )) $(( AY - AH/2 )) 1100; sleep 2
}
python3 -m pip install --quiet --break-system-packages pillow >/dev/null 2>&1 || true
python3 - <<'PY'
from PIL import Image, ImageDraw
im = Image.new('RGB', (800, 600), (120, 170, 220)); d = ImageDraw.Draw(im)
d.ellipse([500, 80, 680, 260], fill=(255, 230, 120)); d.polygon([(0, 450), (300, 250), (800, 480), (800, 600), (0, 600)], fill=(60, 120, 70))
im.save('/tmp/foto1.png')
PY
cat > /tmp/teks1.txt <<'T'
Catatan rapat koperasi. Hari ini kami membahas rencana penjualan minyak atsiri untuk tiga bulan ke depan. Pembeli besar meminta kiriman rutin tiap dua minggu dengan mutu yang sama. Tim produksi perlu menjadwalkan penyulingan lebih awal supaya stok tidak kosong. Bahan baku daun jeruk purut dari petani sekitar sudah cukup, tetapi harga naik sedikit karena musim hujan. Kami sepakat mencatat setiap kiriman di buku besar dan memeriksa kadar minyak sebelum dikemas. Bagian keuangan akan menyiapkan perkiraan biaya dan keuntungan. Bulan depan kami ingin mencoba kemasan kecil untuk dijual langsung ke pelanggan rumah tangga. Semua anggota diminta memberi masukan paling lambat hari Jumat. Rapat ditutup pukul empat sore dengan doa bersama dan makan siang sederhana.
T
echo "Halo dunia, ini contoh teks untuk menguji pin penanda pilihan kata." > /tmp/teks2.txt
echo "Isi lampiran contoh" > /tmp/contoh.txt
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 10
taruh_berkas /tmp/foto1.png foto1.png
taruh_berkas /tmp/teks1.txt teks1.txt
taruh_berkas /tmp/teks2.txt teks2.txt
taruh_berkas /tmp/contoh.txt contoh.txt
# ---- 3. teks minggir di sekitar gambar ----
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1; sleep 10
perintah teks-di:teks1.txt 3
perintah gambar 3
perintah pilih-gambar 3
lihat 6-gambar-terpilih
perintah teks-minggir 3
perintah lepas-pilihan 3
adb shell input keyevent 111; sleep 1
lihat 7-teks-minggir
# ---- 4. header & footer ----
tap_node "Halaman" 2
tap_node "Header & footer" 3
lihat 8-dialog-header
tap_node "Simpan" 3
tap_node "Halaman" 2
lihat 9-header-footer
# ---- 5. lampiran ----
perintah lampiran-uji:contoh.txt 4
lihat 10-lampiran
# ---- 6. pin pilihan teks ketik ----
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1; sleep 10
perintah teks-di:teks2.txt 3
perintah pilih-teks:5:10 3
adb shell input keyevent 111; sleep 1
lihat 11-pin-teks
pin_letak
seret_pin 2 $(dp 120) 0
lihat 12-pin-diseret
pin_letak
tekan_lama_pilihan
lihat 13-menu-tekan-lama
# ---- 7. pin pilihan teks PDF ----
python3 .github/uji/pdf/buat.py /tmp/surat.pdf
taruh_berkas /tmp/surat.pdf surat.pdf
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE --es uji_pdf surat.pdf >/dev/null 2>&1; sleep 15
tap_node "PDF" 2
tap_node "Pilih teks" 2
adb exec-out screencap -p > /tmp/l.png
read PX0 PY0 PX1 PY1 < <(python3 - <<'PY'
from PIL import Image
im = Image.open('/tmp/l.png').convert('RGB'); W, H = im.size; px = im.load()
def runs(vals):
    out = []; start = None; last = None
    for i, v in enumerate(vals):
        if v:
            if start is None: start = i
            elif i - last > 60: out.append((start, last)); start = i
            last = i
    if start is not None: out.append((start, last))
    return out
y = H // 2
rx = max(runs([px[x, y] == (255, 255, 255) for x in range(W)]), key=lambda r: r[1] - r[0])
cx = (rx[0] + rx[1]) // 2
ry = max(runs([px[cx, yy] == (255, 255, 255) for yy in range(H)]), key=lambda r: r[1] - r[0])
print(rx[0], ry[0], rx[1], ry[1])
PY
)
echo "halaman $PX0 $PY0 $PX1 $PY1" >> $OUT/pin.txt
# cari kata: baris gelap pertama di kiri atas halaman
read WX WY < <(python3 - $PX0 $PY0 $PX1 $PY1 <<'PY'
import sys
from PIL import Image
x0, y0, x1, y1 = map(int, sys.argv[1:5])
im = Image.open('/tmp/l.png').convert('L'); px = im.load()
for y in range(y0 + (y1 - y0) // 6, y1):
    xs = [x for x in range(x0, x0 + (x1 - x0) // 2) if px[x, y] < 100]
    if len(xs) > 8:
        print(xs[len(xs) // 3], y); break
PY
)
echo "kata $WX $WY" >> $OUT/pin.txt
[ -n "$WX" ] && adb shell input tap $WX $WY; sleep 3
lihat 14-pdf-pilih-kata
pin_letak
seret_pin 2 $(dp 160) 0
lihat 15-pdf-pin-diseret
pin_letak
tekan_lama_pilihan
lihat 16-pdf-tekan-lama
# ---- 7b. atur posisi foto latar beranda (foto lama tanpa foto asli) ----
taruh_berkas /tmp/foto1.png kepala_uji.jpg
adb shell am force-stop $PKG; sleep 2
adb shell "run-as $PKG cat shared_prefs/hana_prefs.xml" > /tmp/prefs.xml
python3 - <<'PY'
s = open('/tmp/prefs.xml').read()
s = s.replace('</map>', '    <string name="kepala_beranda">kepala_uji.jpg</string>\n</map>')
open('/tmp/prefs2.xml', 'w').write(s)
PY
adb push /tmp/prefs2.xml /data/local/tmp/prefs2.xml >/dev/null
adb shell "run-as $PKG cp /data/local/tmp/prefs2.xml shared_prefs/hana_prefs.xml"
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 9
tap_node "Lainnya" 2
tap_node "Atur posisi foto" 4
lihat 16b-atur-posisi
read L T R B < <(find_bounds "Bingkai foto, geser dan cubit untuk mengatur")
if [ -n "$L" ]; then adb shell input swipe $(( (L+R)/2 )) $(( T + (B-T)/4 )) $(( (L+R)/2 )) $(( T + (B-T)*3/4 )) 700; sleep 2; fi
tap_node "Terapkan" 4
tap_node "Lainnya" 2
tap_node "Atur posisi foto" 4
lihat 16c-atur-lagi-posisi-terakhir
tap_node "Batal" 2
# ---- 8. layar HP ----
adb shell wm size 1080x2340; adb shell wm density 420; sleep 3
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 9
lihat 17-hp-beranda
tap_node "Buku Pertama" 4
lihat 18-hp-isi-buku
adb shell wm size reset; adb shell wm density reset
mkdir -p $OUT/thumb
for f in $(adb shell "run-as $PKG find files -name thumb.png" | tr -d '\r'); do
  adb shell "run-as $PKG cat $f" > $OUT/thumb/$(echo $f | tr '/' '_') 2>/dev/null
done
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -80 > $OUT/logcat.txt
echo selesai

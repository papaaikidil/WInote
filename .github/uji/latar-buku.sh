#!/usr/bin/env bash
# Rumus di tabel (jendela Rumus, ketik "=...", hasil ikut berubah, Jumlahkan sel terpilih) dan dua catatan
# berdampingan (buka, tulis dengan pena di samping, kunci, tukar, seret pembatas, tegak, buka ulang, tutup).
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

baca() { adb shell "run-as $PKG cat files/$1" < /dev/null 2>/dev/null; }
taruh() { adb push "$1" /data/local/tmp/$2 >/dev/null; adb shell "run-as $PKG cp /data/local/tmp/$2 files/$2" < /dev/null; }
idbaru() { baca hana/notes.json | python3 -c "import json,sys; a=sorted(json.load(sys.stdin), key=lambda n: -n['created']); print(a[$1]['id'])"; }
sisip_gambar() { adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_gambar $1" >/dev/null 2>&1; sleep ${2:-5}; }

python3 - <<'PY'
from PIL import Image, ImageDraw
w, h = 1200, 800
im = Image.new('RGB', (w, h)); d = ImageDraw.Draw(im)
for y in range(h):
    t = y / h
    d.line([(0, y), (w, y)], fill=(int(70 + 180 * t), int(140 + 70 * t), int(230 - 80 * t)))
d.ellipse([800, 130, 980, 310], fill=(255, 214, 102))
d.polygon([(0, 560), (300, 340), (600, 550), (880, 380), (1200, 580), (1200, 800), (0, 800)], fill=(70, 150, 90))
im.save('/tmp/foto1.png')
PY
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 8
cepat() { # perintah lalu langsung potret: perintah, jeda, nama
  n=$((n+1)); local nm="$OUT/$(printf %02d $n)-$3.png"
  adb shell "$1; sleep $2; screencap -p /sdcard/c.png" </dev/null
  adb pull /sdcard/c.png "$nm" >/dev/null 2>&1
}
ketik() { adb shell input text "$1"; sleep 1; }
grup() { find_node "$2" | grep -q . || tap_node "$1" 2; }


perintah() { adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_perintah $1" >/dev/null 2>&1; sleep ${2:-4}; }
pena() { # garis pena dari (x0,y0) ke (x1,y1) dalam 12 langkah
  local x0=$1 y0=$2 x1=$3 y1=$4
  adb shell input stylus motionevent DOWN $x0 $y0 </dev/null
  for k in $(seq 1 12); do
    adb shell input stylus motionevent MOVE $((x0 + (x1 - x0) * k / 12)) $((y0 + (y1 - y0) * k / 12 + (k % 2) * 25)) </dev/null
  done
  adb shell input stylus motionevent UP $x1 $y1 </dev/null
  sleep 1
}

# Pembacaan layar diulang bila uiautomator gagal (jangan memakai berkas lama).
find_bounds() {
  local ok=""
  for t in 1 2 3 4; do
    adb shell rm -f /sdcard/ui.xml
    if adb shell uiautomator dump /sdcard/ui.xml 2>&1 | tee -a "$OUT/dump-log.txt" | grep -q dumped; then ok=1; break; fi
    sleep 1
  done
  [ -z "$ok" ] && return 0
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
# Mengetik huruf demi huruf (input text sekaligus kehilangan huruf di emulator).
ketik1() { local s="$1" ch; for ((i=0; i<${#s}; i++)); do ch="${s:$i:1}"; [ "$ch" = " " ] && ch="%s"; adb shell "input text '$ch'"; sleep 0.3; done; sleep 1; }
buka_buku() { find_node "Buku Pertama" | grep -q . && tap_node "Buku Pertama" 3; }
# Layar tetap menyala selama uji (menunggu notifikasi bisa beberapa menit).
adb shell svc power stayon true
adb shell settings put system screen_off_timeout 1800000
tahan() { local p; p=$(find_node "$1"); [ -z "$p" ] && { echo "TIDAK KETEMU: $1" | tee -a $OUT/hilang.txt; return 1; }; set -- $p; adb shell input swipe $1 $2 $1 $2 1100; sleep 2; }
ke_rak() { for k in 1 2 3 4; do find_node "WInote" | grep -q . && return 0; balik 2; done; adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 3; }
kunci_status() { baca hana/notes.json | python3 -c "import json,sys; print([n.get('locked',False) for n in json.load(sys.stdin) if n['id']=='$1'])"; }


buku_status() { baca hana/books.json | python3 -c "import json,sys; print([(b['title'], b.get('locked',False), b.get('backdrop','')) for b in json.load(sys.stdin)])"; }
# Pemilih foto: ketuk foto pertama (pemilih foto sistem atau pengelola berkas).
pilih_foto() {
  sleep 4
  lihat pemilih-foto-$1
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml $OUT/pemilih.xml >/dev/null 2>&1
  local p; p=$(python3 - $OUT/pemilih.xml <<'PY'
import re, sys, html
xml = open(sys.argv[1], encoding='utf-8', errors='ignore').read()
for m in re.finditer(r'<node [^>]*>', xml):
    n = m.group(0)
    t = re.search(r' text="([^"]*)"', n); d = re.search(r'content-desc="([^"]*)"', n)
    tt = html.unescape(t.group(1)) if t else ''; dd = html.unescape(d.group(1)) if d else ''
    if tt == 'foto1.png' or re.match(r'(Photo|Foto|Image|Gambar)\b', dd):
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if b:
            x0, y0, x1, y1 = map(int, b.groups()); print((x0 + x1) // 2, (y0 + y1) // 2); break
PY
)
  echo "foto di: $p" | tee -a $OUT/hasil.txt
  [ -n "$p" ] && adb shell input tap $p
  sleep 5
}

echo "== latar, sampul, kunci buku" | tee -a $OUT/hasil.txt
adb push /tmp/foto1.png /sdcard/Pictures/foto1.png >/dev/null
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/foto1.png >/dev/null 2>&1
adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1
adb shell locksettings set-pin 1234 | tee -a $OUT/hasil.txt
adb shell am start -W -a id.hananote.action.NEW_NOTE -n $PKG/id.hananote.MainActivity --es uji_nama Isibuku >/dev/null 2>&1
sleep 7
NID=$(idbaru 0)
tap_node "Pensil" 1 || true
pena $((W*30/100)) $((H*45/100)) $((W*70/100)) $((H*48/100))
ke_rak
lihat rak-awal

# 1. Latar rak: gradasi.
tap_node "Tampilan aplikasi" 3
tap_node "  Ganti latar rak…" 3 || tap_node "Ganti latar rak…" 3
lihat pilih-latar-rak
tap_node "Laut" 2
tap_node "Pakai" 3
balik 2
ke_rak
lihat rak-laut

# 2. Sampul: pilih foto, atur posisi, pakai.
tahan "Buku Pertama"
tap_node "Ubah nama & sampul" 3
tap_node "Pilih dari galeri…" 2
pilih_foto sampul
lihat atur-sampul
# Perbesar lewat penggeser lalu geser gambar ke kiri.
B=$(find_bounds "Perbesar")
adb shell input swipe $((W*40/100)) $((H*50/100)) $((W*25/100)) $((H*50/100)) 600; sleep 1
lihat atur-sampul-geser
tap_node "Pakai" 4
lihat sampul-dialog
tap_node "Simpan" 3
lihat rak-sampul
echo "buku: $(buku_status)" | tee -a $OUT/hasil.txt

# 3. Latar isi buku: gambar dari galeri.
buka_buku
tap_node "Pilihan buku" 2
tap_node "Latar isi buku…" 3
tap_node "Gambar dari galeri…" 2
pilih_foto latar
lihat atur-latar
tap_node "Pakai" 4
lihat latar-dialog
tap_node "Pakai" 3
lihat buku-latar-gambar
echo "buku: $(buku_status)" | tee -a $OUT/hasil.txt

# 4. Kunci buku.
tap_node "Pilihan buku" 2
tap_node "Kunci buku" 4
ketik1 1234; adb shell input keyevent 66; sleep 4
echo "sesudah kunci: $(buku_status)" | tee -a $OUT/hasil.txt
balik 3
lihat rak-buku-terkunci
tap_node "Buku Pertama" 4
lihat minta-pin-buku
balik 2; sleep 2
lihat layar-buku-terkunci
tap_node "  Buka kunci" 3 || tap_node "Buka kunci" 3
ketik1 1234; adb shell input keyevent 66; sleep 4
lihat buku-terbuka
balik 3
# Catatan di buku terkunci dibuka langsung (seperti dari widget): diminta PIN.
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id $NID >/dev/null 2>&1
sleep 4
balik 2; sleep 2
lihat catatan-di-buku-terkunci
ke_rak
tahan "Buku Pertama"
tap_node "Lepas kunci buku" 4
ketik1 1234; adb shell input keyevent 66; sleep 4
echo "sesudah lepas: $(buku_status)" | tee -a $OUT/hasil.txt
adb shell locksettings clear --old 1234 | tee -a $OUT/hasil.txt
adb shell "run-as $PKG ls files/hana/covers 2>/dev/null; run-as $PKG ls files/covers 2>/dev/null" < /dev/null | tee -a $OUT/hasil.txt
adb shell "run-as $PKG sh -c 'cat files/crash/* 2>/dev/null'" < /dev/null > $OUT/app-crash.txt
adb logcat -d -b crash > $OUT/crash.txt 2>&1
echo selesai | tee -a $OUT/hasil.txt

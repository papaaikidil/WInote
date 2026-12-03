#!/usr/bin/env bash
# Kunci posisi gambar (seret tidak menggeser, tersimpan, buka kunci) dan penanda bacaan berketerangan di Mode baca
# (tombol, tahan jari, ketuk penanda, daftar, loncat, buka ulang, ukuran HP, hapus satu, hapus semua).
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
# Pusat piksel berwarna (r g b, toleransi) di potret terakhir: "x y jumlah" atau kosong.
pusat() {
  adb exec-out screencap -p > /tmp/p.png
  python3 - "$1" "$2" "$3" "${4:-10}" <<'PY'
import sys
from PIL import Image
r, g, b, tol = map(int, sys.argv[1:5])
im = Image.open('/tmp/p.png').convert('RGB'); W, H = im.size; px = im.load()
xs = []; ys = []
for y in range(0, H, 3):
    for x in range(0, W, 3):
        p = px[x, y]
        if abs(p[0] - r) <= tol and abs(p[1] - g) <= tol and abs(p[2] - b) <= tol:
            xs.append(x); ys.append(y)
if len(xs) > 10:
    print(sum(xs) // len(xs), sum(ys) // len(ys), len(xs))
PY
}
ada() { find_bounds "$1" | grep -q . && echo "ADA: $1" | tee -a $OUT/hasil.txt || echo "TIDAK ADA: $1" | tee -a $OUT/hasil.txt; }
ada_teks() { # teks mengandung $1 di layar
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/u.xml >/dev/null 2>&1
  grep -q "$1" /tmp/u.xml && echo "ADA TEKS: $1" | tee -a $OUT/hasil.txt || echo "TIDAK ADA TEKS: $1" | tee -a $OUT/hasil.txt
}
CX=$((W / 2)); CY=$((H / 2))

# ---------- 1. Kunci posisi gambar ----------
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 8
A=$(idbaru 0)
echo "catatan A: $A" | tee -a $OUT/hasil.txt
taruh /tmp/foto1.png foto1.png
perintah gambar 5
lihat gambar-terpilih
echo "matahari awal: $(pusat 255 214 102)" | tee -a $OUT/hasil.txt
tap_node "Kunci" 3 || perintah kunci 3
lihat terkunci
ada "Buka kunci"
# Seret dengan jari: tidak bergeser, muncul pemberitahuan.
adb shell input swipe $CX $CY $((CX + 300)) $((CY + 200)) 900; sleep 2
lihat seret-terkunci
ada_teks "Terkunci, jadi tidak bergeser"
echo "matahari sesudah seret terkunci: $(pusat 255 214 102)" | tee -a $OUT/hasil.txt
# Buka ulang catatan: kunci tersimpan.
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id "$A" >/dev/null 2>&1; sleep 8
perintah pilih-gambar 3
lihat dibuka-ulang-terpilih
ada "Buka kunci"
# Buka kunci lalu seret: bergeser.
tap_node "Buka kunci" 3 || perintah buka-kunci 3
adb shell input swipe $CX $CY $((CX + 300)) $((CY + 200)) 900; sleep 3
lihat seret-tidak-terkunci
echo "matahari sesudah buka kunci + seret: $(pusat 255 214 102)" | tee -a $OUT/hasil.txt
# Urungkan pindahan, lalu kunci lagi lewat menu tahan.
tap_node "Selesai" 2 || true

# ---------- 2. Penanda bacaan ----------
perintah halaman-baru 4
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id "$A" >/dev/null 2>&1; sleep 8
tap_node "Mode baca (hanya membaca)" 4
lihat mode-baca
# Penanda 1 lewat tombol: ungu, berketerangan.
tap_node "Tambah penanda" 3
lihat jendela-penanda-baru
tap_node "Keterangan penanda" 2
adb shell input text "Pasal%s5%sdenda%sketerlambatan"; sleep 1
adb shell input keyevent 111; sleep 1
tap_node "Warna Ungu" 1
tap_node "Simpan" 3
lihat penanda-tombol
# Penanda 2: tahan jari di halaman.
adb shell input swipe $((W * 30 / 100)) $((H * 70 / 100)) $((W * 30 / 100)) $((H * 70 / 100)) 1600; sleep 3
lihat jendela-penanda-tahan
tap_node "Keterangan penanda" 2
adb shell input text "Cek%sangka%sini"; sleep 1
adb shell input keyevent 111; sleep 1
tap_node "Warna Hijau" 1
tap_node "Simpan" 3
lihat penanda-tahan
# Ketuk penanda ungu di halaman: jendelanya terbuka.
P=$(pusat 138 85 200 8)
echo "penanda ungu di layar: $P" | tee -a $OUT/hasil.txt
if [ -n "$P" ]; then set -- $P; adb shell input tap $1 $2; sleep 3; fi
lihat ketuk-penanda
ada_teks "Pasal 5 denda keterlambatan"
tap_node "Tutup" 2
# Halaman 2 (sapu ke kiri), penanda ketiga tanpa keterangan.
adb shell input swipe $((W * 85 / 100)) $CY $((W * 15 / 100)) $CY 300; sleep 4
tap_node "Tambah penanda" 3
tap_node "Simpan" 3
lihat penanda-hal2
# Daftar penanda: loncat ke penanda 1.
tap_node "Daftar penanda" 3
lihat daftar-penanda
tap_node "Penanda 1" 4
lihat loncat-penanda-1
# Buka ulang: penanda tersimpan.
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id "$A" >/dev/null 2>&1; sleep 8
lihat dibuka-ulang-baca
baca hana/notes/$A/marks.json | tee $OUT/marks.json; echo | tee -a $OUT/hasil.txt

# ---------- 3. Ukuran HP: bilah Mode baca, daftar, hapus ----------
adb shell wm size 1080x2400; adb shell wm density 420; sleep 6
W=1080; H=2400; DEN=420; CX=540; CY=1200
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id "$A" >/dev/null 2>&1; sleep 8
lihat hp-baca
tap_node "Layar penuh untuk membaca" 3 || true
lihat hp-baca-penuh
tap_node "Daftar penanda" 3
lihat hp-daftar
tap_node "Hapus penanda 2" 3
lihat hp-hapus-satu
tap_node "Ubah penanda 1" 3
lihat hp-ubah
tap_node "Hapus" 2
tap_node "Ya, hapus" 3
lihat hp-hapus-dari-jendela
tap_node "Daftar penanda" 3 || true
tap_node "Hapus semua" 2
lihat hp-yakin
tap_node "Yakin hapus semua?" 3
lihat hp-kosong
tap_node "Tutup" 2
echo "marks.json sesudah hapus semua: [$(baca hana/notes/$A/marks.json)]" | tee -a $OUT/hasil.txt
lihat hp-akhir
adb shell wm size reset; adb shell wm density reset
adb logcat -d | grep -E "FATAL EXCEPTION" -A25 | tail -60 > $OUT/logcat.txt
echo selesai

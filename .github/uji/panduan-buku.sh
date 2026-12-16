#!/usr/bin/env bash
# Tangkapan layar untuk buku panduan WInote: beranda, buku, catatan (tulisan tangan, centang, gelembung),
# kelompok fitur, dialog-dialog, ruang gambar, dan tampilan HP.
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
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
tulis() {
  (cd /tmp && python3 $OLDPWD/.github/uji/tulis-panduan.py $TSDEV $TSMX $TSMY $W $H $OLDPWD/.github/uji/aset/panduan-goresan.json "$@")
  adb shell rm -rf /data/local/tmp/g
  adb push /tmp/g /data/local/tmp/ >/dev/null 2>&1
  adb shell sh /data/local/tmp/g/run.sh
  sleep 2
}
# Cari simpul dengan pola (regex) teks/keterangan; "awal" = paling atas, "akhir" = paling bawah, angka = urutan baca ke-k.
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
ketik() { adb shell input text "$(echo "$1" | sed 's/ /%s/g')"; sleep 1; }
tahan() {
  local p; p=$(find_node "$1")
  if [ -z "$p" ]; then echo "TIDAK KETEMU (tahan): $1" | tee -a $OUT/hilang.txt; return 1; fi
  set -- $p; adb shell input swipe $1 $2 $1 $2 1000; sleep 3
}
# Warna ke-k di panel "Warna dan ketebalan" (0 hitam, 1 biru, 2 merah, 3 hijau, 4 ungu, 5 oranye), lalu ketebalan terbesar.
warna_pena() {
  ketuk_re '^[0-9]+,[0-9]+ mm$' awal 3 || return 1
  [ "${2:-}" = "lihat" ] && lihat panel-warna-tebal
  ketuk_re '^Warna$' $1 2
  cari_re '^Ketebalan' | grep -q . || ketuk_re '^[0-9]+,[0-9]+ mm$' awal 3
  ketuk_re '^[0-9]+,[0-9]+ mm$' akhir 2
  cari_re '^Ketebalan' | grep -q . && balik 2
  return 0
}
alat() { # alat SEKARANG BARU
  tap_node "$1" 3 || ketuk_re '^(Pena|Stabilo|Gelembung|Spidol|Kuas)$' awal 3
  [ "${3:-}" = "lihat" ] && lihat menu-alat
  ketuk_re "^$2\$" akhir 3
}
tutup_grup() { for g in Sisipkan Suara Tulisan Alat Halaman PDF; do find_node "Sembunyikan $g" | grep -q . && tap_node "Sembunyikan $g" 2; done; return 0; }
jaga() { # kembali ke aplikasi bila terlempar keluar
  adb shell dumpsys activity activities 2>/dev/null | grep -q "topResumedActivity.*$PKG" || { echo "KELUAR APLIKASI di $1" | tee -a $OUT/hilang.txt; adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 6; }
}

# ================= 1. BERANDA & BUKU (tablet) =================
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 10
lihat beranda-awal
pertama=1
for nm in "Jurnal Harian" "Kuliah" "Resep Dapur" "Proyek Kerja"; do
  tap_node "Buku Baru" 3
  ketik "$nm"
  [ $pertama = 1 ] && { lihat dialog-buku-baru; pertama=0; }
  tap_node "Buat buku" 3 || tap_node "Buat" 3
  for k in 1 2 3; do find_node "Koleksi Buku" | grep -q . && break; balik 2; done
done
lihat beranda-buku
tap_node "Tampilan daftar" 3; lihat beranda-daftar; tap_node "Tampilan kisi" 3
tap_node "Lainnya" 3; lihat menu-lainnya; balik 2
tahan "Resep Dapur"; lihat menu-buku; balik 2
tahan "Sapaan, tahan lama untuk mengubah"; lihat dialog-sapaan; balik 2
jaga sapaan

# ================= 2. ISI BUKU & CATATAN BARU =================
tap_node "Jurnal Harian" 5
lihat buku-kosong
tap_node "Tambah catatan atau gambar" 3; lihat menu-tambah
tap_node "Catatan baru" 3; lihat dialog-catatan-baru
tap_node "Nama catatan" 2 || true
adb shell input keyevent 123; for k in $(seq 1 30); do adb shell input keyevent 67; done
ketik "Rencana Minggu Ini"
tap_node "Buat" 9
jaga buat-catatan

# ================= 3. EDITOR CATATAN (tablet) =================
tutup_grup
lihat editor-kosong
tap_node "Tampilkan Sisipkan" 3; lihat grup-sisipkan
tap_node "Centang" 3
ketik "Belanja bahan kue"; adb shell input keyevent 66; sleep 1
ketik "Setor laporan ke kantor"; adb shell input keyevent 66; sleep 1
ketik "Olahraga pagi"
lihat mengetik-centang
tap_node "Selesai mengetik" 3 || balik 2
for g in Suara Tulisan Alat Halaman PDF; do tap_node "Tampilkan $g" 3 && lihat grup-$g; done
tutup_grup
tap_node "Pensil" 2 || true
warna_pena 1 lihat
tulis judul
alat Pena Stabilo lihat
tulis stabilo
alat Stabilo Pena
warna_pena 5; tulis bintang
warna_pena 2; tulis jangan lingkar
alat Pena Gelembung
warna_pena 4; tulis halo
lihat catatan-jadi
# Pilih (laso) di sekitar bintang
tap_node "Pilih" 3 && { tulis laso; lihat pilih-laso; }
adb shell input tap $((W*80/100)) $((H*90/100)); sleep 2
tap_node "Pensil" 2 || true
jaga editor
# Stiker
tap_node "Tampilkan Sisipkan" 3; tap_node "Stiker" 4; lihat dialog-stiker
tap_node "Kata semangat" 3; lihat stiker-semangat; balik 2
# Tabel, bentuk, bingkai
tap_node "Tabel" 3; lihat dialog-tabel; balik 2
tap_node "Bentuk" 3; lihat dialog-bentuk; balik 2
tap_node "Bingkai" 3; lihat dialog-bingkai; balik 2
tap_node "Tanggal" 3; lihat dialog-tanggal; balik 2
jaga sisipkan
tutup_grup
# Alat: kertas, ekspor, kartu hafalan
tap_node "Tampilkan Alat" 3
tap_node "Kertas" 4; lihat dialog-kertas; balik 2
tap_node "Ekspor" 4; lihat dialog-ekspor; balik 2
tap_node "Kartu hafalan" 4; lihat kartu-hafalan; balik 2
tutup_grup
tap_node "Tampilkan Halaman" 3
tap_node "Header & footer" 4; lihat dialog-header; balik 2
tutup_grup
jaga alat
tap_node "Pilihan lain" 3; lihat menu-pilihan-lain; balik 2
tap_node "Cari di catatan" 3 && { ketik "kue"; adb shell input keyevent 66; sleep 3; lihat cari-di-catatan; tap_node "Tutup pencarian" 2 || balik 2; }
ketuk_re '^Mode baca' awal 5 && { lihat mode-baca; tap_node "Keluar dari mode baca" 3 || balik 2; }
jaga baca
balik 4
lihat buku-isi
tahan "Rencana Minggu Ini"; lihat menu-kartu-catatan
tap_node "Tandai sebagai buku bacaan" 3 || balik 2
lihat buku-bacaan
balik 3
jaga kembali

# ================= 4. MENU SAMPING & PENGATURAN =================
lihat beranda-isi
tap_node "Tampilan aplikasi" 4 && { lihat dialog-tampilan; balik 2; }
tap_node "Gaya tulisan" 4 && { lihat dialog-gaya-tulisan; balik 2; }
ketuk_re '^Sinkron' awal 4 && { lihat dialog-sinkron; balik 2; }
tap_node "Cadangan" 4 && { lihat dialog-cadangan; balik 2; }
tap_node "Agenda" 4 && { lihat agenda; balik 2; }
tap_node "Sampah" 4 && { lihat sampah; balik 2; }
jaga samping
tap_node "Cari" 3 && { ketik "laporan"; sleep 3; lihat cari-beranda; balik 2; balik 2; }
jaga cari

# ================= 5. RUANG GAMBAR =================
adb shell am start -n $PKG/id.goresan.DrawActivity; sleep 20
lihat galeri-gambar
tap_node "Kanvas baru" 4 && lihat dialog-kanvas-baru
tap_node "Ukuran siap pakai" 3; tap_node "Persegi" 3
tap_node "Buat" 25
lihat kanvas-kosong
tulis sketsa
lihat kanvas-sketsa
tap_node "Kuas" 4; lihat pustaka-kuas; tap_node "Kuas" 3 || balik 2
tap_node "Layer" 4; lihat panel-layer; tap_node "Layer" 3 || balik 2
adb shell input tap $((W - $(dp 32))) $(dp 26); sleep 4; lihat panel-warna-gambar
adb shell input tap $((W*50/100)) $((H*93/100)); sleep 2
tap_node "Penyesuaian" 4 && { lihat menu-penyesuaian; balik 2; }
tap_node "Aksi" 4 && { lihat menu-aksi; tap_node "Aksi" 2 || balik 2; }
tap_node "Pilihan" 4 && { lihat menu-pilihan; tap_node "Pilihan" 2 || balik 2; }
tap_node "Galeri" 6 && lihat galeri-isi

# ================= 6. TAMPILAN HP =================
adb shell am force-stop $PKG; sleep 1
adb shell wm size 1080x2340; adb shell wm density 420; sleep 4
W=1080; H=2340; DEN=420
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 8
lihat hp-beranda
tap_node "Lainnya" 3 && { lihat hp-lainnya; balik 2; }
tap_node "Jurnal Harian" 5; lihat hp-buku
tap_node "Rencana Minggu Ini" 8; lihat hp-editor
tap_node "Tampilkan Sisipkan" 3 && lihat hp-sisipkan
tutup_grup
tap_node "Tampilkan Alat" 3 && lihat hp-alat
tutup_grup
adb shell wm size reset; adb shell wm density reset
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A20 | tail -80 > $OUT/logcat.txt
echo selesai

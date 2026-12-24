#!/usr/bin/env bash
# Atur Urutan presentasi mind map: geser, ketik nomor, urungkan, tersimpan, dan dipakai presentasi.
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
python3 - <<'PY'
from PIL import Image, ImageDraw
im = Image.new('RGB', (600, 400), (40, 90, 140))
d = ImageDraw.Draw(im)
for k in range(0, 600, 40):
    d.line([(k, 0), (k + 200, 400)], fill=(70, 130, 180), width=14)
im.save('/tmp/latar.png')
PY
A=.github/uji/aset
taruh /tmp/foto1.png foto1.png
taruh /tmp/latar.png latar.png
taruh $A/uji-gerak.gif uji-gerak.gif
taruh $A/uji-video.mp4 uji-video.mp4
taruh $A/uji-suara.m4a uji-suara.m4a

# ---------- 1. Mind map dengan kartu bermedia ----------
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 8
tap_node "Buat" 7
NID=$(idbaru 0)
echo "catatan: $NID" | tee -a $OUT/hasil.txt
perintah mindmap 5
perintah "kartu:0:gambar=foto1.png\;model=POLAROID\;warnateks=#FFD54F\;rata=RIGHT\;bingkai=HEART\;bentuk=NONE\;teks=Foto_kebun_utama." 3
perintah "kartu:1:gambar=foto1.png\;model=FULL\;rata=JUSTIFY\;bingkai=CLOUD\;bentuk=NONE\;teks=Kebun_jeruk_purut_dipanen_tiap_tiga_bulan_lalu_daunnya_disuling_menjadi_minyak_atsiri_untuk_dikirim_ke_pabrik_dan_sebagian_dijual_eceran_dengan_merek_sendiri_supaya_untungnya_lebih_besar_serta_dikenal_pembeli_di_kota_sekitar_dan_pelanggan_lama_yang_rutin_memesan_setiap_bulan_tanpa_perlu_ditawari_lagi" 3
perintah "kartu:2:gambar=foto1.png\;model=CIRCLE\;bingkai=STAR\;bentuk=STICKY\;latar=latar.png\;jelas=0.2\;teks=Panen_bulan_Maret." 3
perintah "kartu:4:gambar=foto1.png\;model=SIDE\;warnateks=#4FC3F7\;rata=CENTER\;bentuk=NONE\;teks=Kebun_jeruk_purut_dipanen_tiap_tiga_bulan_lalu_daunnya_disuling_menjadi_minyak_atsiri_untuk_dikirim_ke_pabrik_dan_sebagian_dijual_eceran_dengan_merek_sendiri_supaya_untungnya_lebih_besar_serta_dikenal_pembeli_di_kota_sekitar_dan_pelanggan_lama_yang_rutin_memesan_setiap_bulan_tanpa_perlu_ditawari_lagi" 3
perintah pilih-mindmap 3
buka() { p=$(find_node "Atur Urutan"); [ -z "$p" ] && tap_node "Tampilkan bilah seleksi" 2; tap_node "Atur Urutan" 3; }
geser() { # dari-label ke-label
  local a b; a=$(find_node "Geser $1"); b=$(find_node "Geser $2")
  [ -z "$a" -o -z "$b" ] && { echo "TIDAK KETEMU geser $1 $2" | tee -a $OUT/hilang.txt; return; }
  set -- $a $b
  adb shell input swipe $1 $2 $3 $(( $4 + $(dp 8) )) 1500; sleep 2
}
lihat peta-awal
buka; lihat daftar-awal
geser 1 3; lihat sesudah-geser
tap_node "Nomor 3" 2; adb shell input text 1; sleep 1; lihat isi-nomor; tap_node "Pindahkan" 2; lihat sesudah-nomor
tap_node "Urungkan" 2; lihat sesudah-urungkan
tap_node "Selesai" 3; lihat sesudah-selesai
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 8
tap_node "Catatan $(adb shell date +%-d | tr -d '\r') Des" 7
lihat mulai-ulang
perintah pilih-mindmap 3
buka; lihat daftar-tersimpan
tap_node "Batal" 2
tap_node "Presentasikan" 3; tap_node "Langit malam" 1; lihat jendela; tap_node "Mulai" 6
for i in 1 2 3 4 5 6; do adb shell input tap $((W * 80 / 100)) $((H / 2)); sleep 3; shot presentasi-$i; done
balik 3
perintah penjelasan:1 6; balik 3; lihat nomor-di-peta
perintah pilih-mindmap 3
buka; tap_node "Kembalikan urutan awal" 2; lihat urutan-awal; tap_node "Selesai" 3
adb shell wm size 1080x2340; adb shell wm density 420; sleep 6
perintah pilih-mindmap 4
buka; lihat hp-daftar
adb shell wm size reset; adb shell wm density reset
adb logcat -d | grep -iE "FATAL|AndroidRuntime: java" | tail -40 > $OUT/logcat.txt
echo selesai

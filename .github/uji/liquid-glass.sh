#!/usr/bin/env bash
# Liquid Glass (0.1.222): beranda, isi buku, layar menulis, Tampilan aplikasi, HP, mode gelap.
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
# sendevent perlu akses root ke /dev/input (citra google_apis mengizinkan adb root).
adb root; sleep 6; adb wait-for-device; sleep 4
adb shell id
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
warna_pena() { # warna_pena INDEKS_WARNA [lihat|-] [akhir|INDEKS_TEBAL]
  ketuk_re '^[0-9]+,[0-9]+ mm$' awal 3 || return 1
  [ "${2:-}" = "lihat" ] && lihat panel-warna-tebal
  ketuk_re '^Warna$' $1 2
  cari_re '^Ketebalan' | grep -q . || ketuk_re '^[0-9]+,[0-9]+ mm$' awal 3
  ketuk_re '^[0-9]+,[0-9]+ mm$' ${3:-akhir} 2
  cari_re '^Ketebalan' | grep -q . && balik 2
  return 0
}
alat() { # alat SEKARANG BARU
  tap_node "$1" 3 || ketuk_re "^(Alat tulis: )?$1\$" awal 3 || ketuk_re '^(Pena|Stabilo|Gelembung|Spidol|Kuas)$' awal 3
  [ "${3:-}" = "lihat" ] && lihat menu-alat
  ketuk_re "^$2\$" akhir 3
}
tutup_keyboard() { adb shell dumpsys input_method | grep -q "mInputShown=true" && balik 2; return 0; }
tutup_grup() { for g in Sisipkan Suara Tulisan Alat Halaman PDF; do find_node "Sembunyikan $g" | grep -q . && tap_node "Sembunyikan $g" 2; done; return 0; }
jaga() { # kembali ke aplikasi bila terlempar keluar
  adb shell dumpsys activity activities 2>/dev/null | grep -q "topResumedActivity.*$PKG" || { echo "KELUAR APLIKASI di $1" | tee -a $OUT/hilang.txt; adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 6; }
}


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

# ---- 1. nyalakan Liquid Glass lewat pengaturan tersimpan ----
mulai 10
prefs_tulis '    <boolean name="theme_liquid" value="true" />\n    <string name="theme_accent">DAUN</string>\n    <int name="theme_glass_clear" value="40" />'
mulai 8
lihat beranda-tablet
# ---- 2. catatan berisi ----
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1; sleep 9
lihat editor-awal
tap_node "Centang" 3
ketik "Belanja bahan kue"; adb shell input keyevent 66; sleep 1
ketik "Setor laporan"; adb shell input keyevent 66; sleep 1
ketik "Olahraga pagi"
tutup_keyboard
tap_node "Selesai" 3 || true
tap_node "Pensil" 2 || true
warna_pena 2; tulis judul2
alat Pena Stabilo; tulis stabilo2
alat Stabilo Pena
warna_pena 6; tulis bintang2
warna_pena 3; tulis jangan2 lingkar2
alat Pena Gelembung
warna_pena 5 - 2; tulis halo2
lihat editor-isi
ketuk_re '^[0-9]+,[0-9]+ mm$' awal 3 && { lihat panel-warna; balik 2; }
tap_node "Alat" 3 && lihat grup-alat
tap_node "Alat" 2
jaga editor
# menu tindakan editor (kaca)
tap_node "Pilihan lain" 3 && { lihat menu-editor; balik 2; }
# gaya garis putus-putus (kuas yang sedang dipakai: Gelembung)
ketuk_re '^[0-9]+,[0-9]+ mm$' awal 3 && {
  # Panel pengaturan kuas: gulir ke bawah sampai bagian Gaya garis.
  p=$(cari_re '^Ketebalan' awal)
  if [ -n "$p" ]; then set -- $p; for k in 1 2 3; do adb shell input swipe $1 $((H*80/100)) $1 $((H*25/100)) 500; sleep 1; done; fi
  ketuk_re '^Putus-putus$' akhir 2 && lihat gaya-garis
  balik 2
  cari_re '^Ketebalan' | grep -q . && balik 2
}
tulis laso2
lihat garis-putus
# bentuk kertas dan latar layar menulis
tap_node "Pilihan lain" 3 && ketuk_re '^Pengaturan kertas$' awal 4 && {
  adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*20/100)) 600; sleep 2
  adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*20/100)) 600; sleep 2
  lihat kertas-bentuk
  ketuk_re 'Latar layar menulis' akhir 4 && {
    lihat latar-tulis
    ketuk_re '^Hutan$' awal 2
    ketuk_re '^Pakai$' awal 3
  }
  ketuk_re '^Batal$' akhir 3
}
jaga kertas
lihat editor-hutan
balik 4
lihat buku-isi
balik 3
jaga beranda
lihat beranda-isi
tap_node "Lainnya" 3 && { lihat menu-lainnya; balik 2; }
# ---- 3. Tampilan aplikasi ----
tap_node "Tampilan aplikasi" 4 && {
  lihat tampilan-1
  adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*35/100)) 600; sleep 2
  lihat tampilan-2
  ketuk_re 'Atur gaya kaca' awal 4 && {
    lihat gaya-kaca
    ketuk_re '^Langit$' awal 3 && lihat gaya-langit
    ketuk_re '^Daun$' awal 2
    adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 600; sleep 2
    lihat gaya-kaca-bawah
    ketuk_re '^Selesai$' akhir 2
  }
  balik 2
}
jaga tampilan
# ---- 4. HP ----
adb shell am force-stop $PKG; sleep 1
adb shell wm size 1080x2340; adb shell wm density 420; sleep 4
W=1080; H=2340; DEN=420
mulai 8
lihat hp-beranda
tap_node "Buku Pertama" 5; lihat hp-buku
ketuk_re '^Catatan ' awal 8 && { lihat hp-editor; tap_node "Sisipkan" 3; lihat hp-sisipkan; balik 2; }
adb shell wm size reset; adb shell wm density reset
W=2560; H=1800; DEN=320
# ---- 5. mode gelap ----
prefs_tulis '    <string name="theme_mode">DARK</string>'
mulai 8
lihat gelap-beranda
tap_node "Buku Pertama" 5
ketuk_re '^Catatan ' awal 8 && lihat gelap-editor
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" -A25 | tail -100 > $OUT/logcat.txt
echo selesai

#!/bin/bash
# Kuas khat baru di ruang gambar, dan dua tombol melayang di beranda.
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
# sendevent perlu akses root ke /dev/input (citra google_apis mengizinkan adb root).
adb root; sleep 6; adb wait-for-device; sleep 4
adb shell id
# Perangkat sentuh emulator (multi-sentuh) untuk sendevent.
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
gerak() {
  (cd /tmp && python3 $OLDPWD/.github/uji/gerak.py $TSDEV $TSMX $TSMY $W $H $DEN "$@")
  adb shell rm -rf /data/local/tmp/g
  adb push /tmp/g /data/local/tmp/ >/dev/null 2>&1
  adb shell sh /data/local/tmp/g/run.sh
  sleep 1.5
}
for k in $(seq 1 60); do adb shell service check activity 2>/dev/null | grep -q "found" && break; sleep 3; done
ketik() { local s="$1"; for ((i=0; i<${#s}; i++)); do adb shell input text "${s:$i:1}"; sleep 0.4; done; }
ADB_BIN=$(type -P adb); adb() { timeout 40 "$ADB_BIN" "$@"; }
( command adb logcat -v time > $OUT/logcat-semua.txt 2>&1 & )
# ---- Beranda (tablet) ----
mulai 12
lihat beranda-tablet
tap_node "Tambah" 2; lihat menu-tambah
tap_node "Buku baru" 3
adb shell input text "Latihan"; sleep 1
tap_node "Buat buku" 4; lihat buku-jadi
balik 3
tap_node "Pengaturan beranda" 2; lihat menu-gerigi
balik 2
tap_node "Tambah" 2; tap_node "Catatan baru" 3; lihat pilih-buku
tap_node "Buku baru" 3
adb shell input text "Khot"; sleep 1
tap_node "Buat buku" 3; lihat catatan-baru-setelah-buku
tap_node "Buat" 8; lihat editor
balik 3; lihat sesudah-kembali
balik 3; lihat beranda-berisi
# ---- Beranda (HP) ----
adb shell wm size 1080x2340; adb shell wm density 420; sleep 6
adb shell am force-stop $PKG; mulai 10
lihat beranda-hp
tap_node "Tambah" 2; lihat menu-tambah-hp
tap_node "Gambar baru" 3; lihat pilih-buku-gambar
balik 2
adb shell wm size reset; adb shell wm density reset; sleep 6
# ---- Ruang gambar: kuas khat ----
SIZE=$(adb shell wm size | tail -1 | sed 's/.*: //' | tr -d '\r'); W=${SIZE%x*}; H=${SIZE#*x}
DEN=$(adb shell wm density | tail -1 | sed 's/.*: //' | tr -d '\r')
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/id.goresan.DrawActivity --ez uji_buat true --es uji_warna 7A1F1F >/dev/null 2>&1
sleep 20
lihat gambar-awal
cari_kuas() {
  tap_node "Kuas" 3 || true
  if tap_node "Cari kuas atau daftar…" 2; then ketik "$1"; sleep 3; adb shell input keyevent KEYCODE_ENTER; sleep 2; fi
  tap_node "$2" 3 || echo "KUAS TIDAK KETEMU: $2" | tee -a $OUT/hilang.txt
  lihat "pustaka"
  tap_node "Kuas" 3 || true
}
g() { adb shell input swipe $((W*$1/100)) $((H*$2/100)) $((W*$3/100)) $((H*$4/100)) $5; sleep 1.2; }
titik() { adb shell input tap $((W*$1/100)) $((H*$2/100)); sleep 1.2; }
pola() { local y=$1
  g 12 $y 28 $y 1200                      # mendatar, diangkat pelan
  g 33 $((y-6)) 33 $((y+6)) 900           # tegak
  g 38 $((y+5)) 46 $((y-5)) 900           # miring /
  g 50 $((y-5)) 58 $((y+5)) 900           # miring \
  g 64 $y 80 $((y-3)) 120                 # sapuan cepat (ekor)
  titik 86 $y                             # titik belah ketupat
}
y=20
for b in "Khat Tsuluts" "Khat Naskhi" "Khat Riq'ah"; do
  if [ "$b" = "Khat Riq'ah" ]; then cari_kuas Riq "$b"; else cari_kuas Khat "$b"; fi
  pola $y
  y=$((y+22))
done
gerak jalur 14 88 24 80 34 90 46 82 58 90 70 84 84 80
lihat tiga-kuas-khat
ketuk_re "Sudut qalam.*" awal 2; lihat penggeser-sudut
ketuk_re "Sudut qalam.*" awal 1
# ---- ukuran besar ----
( adb shell input swipe $(dp 32) $((H*42/100)) $(dp 32) $((H*5/100)) 4000 ) & sleep 3; lihat ukuran-maks; wait; sleep 1
g 30 50 70 50 800
lihat goresan-maks
tap_node "Urungkan" 2; lihat sesudah-urung
adb shell input swipe $(dp 32) $((H*25/100)) $(dp 32) $((H*75/100)) 900; sleep 2
# ---- layer, alpha lock, seret warna ----
tap_node "Layer" 2; lihat panel-layer
tap_node "Tambah layer" 2; lihat layer-baru
tap_node "Layer" 2
cari_kuas Khat "Qalam Rata (tanpa ekor)"
gerak jalur 62 30 80 30 80 55 62 55 62 30
lihat kotak-garis
P=$(find_node "Layer"); set -- $P
adb shell input swipe $(( $1 + $(dp 46) )) $2 $((W*71/100)) $((H*43/100)) 900; sleep 4
lihat sesudah-seret-warna
tap_node "Layer" 2
L=$(cari_re "^Layer [0-9]+$" awal); [ -n "$L" ] && gerak geser2xy $L 220
sleep 2; lihat alpha-lock
tap_node "Layer" 2
P=$(find_node "Layer"); set -- $P
tap_node "Kuas" 2
g 55 43 88 43 700
lihat goresan-di-alpha-lock
adb logcat -d | grep -iE "FATAL|AndroidRuntime" | tail -40 > $OUT/logcat.txt
echo selesai

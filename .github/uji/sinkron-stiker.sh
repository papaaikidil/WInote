#!/usr/bin/env bash
# Stiker gambar ikut sinkron Google Drive (Drive tiruan di folder lokal, dua "perangkat" A dan B): stiker baru
# di A sampai ke B, stiker yang dihapus di B ikut terhapus di A dan di awan.
#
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

# ---------- Alat bantu: dua "perangkat" (folder data hana-A dan hana-B) berbagi awan tiruan (folder uji-awan) ----------
uji_cfg() {
  local b64; b64=$(printf '%s' "$1" | base64 -w0)
  adb shell "run-as $PKG sh -c 'mkdir -p files && echo $b64 | base64 -d > files/uji.json'" < /dev/null
}
baca() { adb shell "run-as $PKG cat files/$1" < /dev/null 2>/dev/null; }
perangkat() {
  uji_cfg "{\"root\":\"hana-$1\",\"awan\":true,\"manual\":true}"
  adb shell am force-stop $PKG; sleep 1
  adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 8
  echo "=== perangkat $1 ===" | tee -a $OUT/hasil.txt
}
# sinkron PERANGKAT [judul|hapus NILAI]: (ganti judul / hapus catatan dulu, lalu) sinkron sekarang.
sinkron() {
  local ex=""
  [ -n "$2" ] && ex="--es uji_$2 '$3'"
  adb shell "run-as $PKG rm -f files/hana-$1/sinkron-hasil.txt" < /dev/null
  adb shell "am start -n $PKG/id.hananote.MainActivity --ez uji_sinkron true $ex" >/dev/null 2>&1
  local r=""
  for k in $(seq 1 45); do r=$(baca hana-$1/sinkron-hasil.txt); [ -n "$r" ] && break; sleep 2; done
  echo "sinkron $1 ${2:+($2)}: ${r:-TIDAK SELESAI}" | tee -a $OUT/hasil.txt
  sleep 2
}
daftar() {
  { echo "-- catatan $1:"; baca hana-$1/notes.json | python3 -c "import json,sys; a=json.load(sys.stdin); [print('  ', n['title'], '|', n['id'][:8], '| hal', n.get('pages')) for n in sorted(a, key=lambda n: n['created'])]"
    echo "-- sampah $1:"; baca hana-$1/trash.json | python3 -c "import json,sys; a=json.load(sys.stdin); [print('  ', n['title'], '|', n['id'][:8]) for n in a.get('notes', [])]" 2>/dev/null
    echo "-- buku $1:"; baca hana-$1/books.json | python3 -c "import json,sys; a=json.load(sys.stdin); [print('  ', b['title'], '|', b['id'][:8]) for b in a]"; } | tee -a $OUT/hasil.txt
}
idke() { baca hana-$1/notes.json | python3 -c "import json,sys; a=sorted(json.load(sys.stdin), key=lambda n: n['created']); print(a[$2]['id'])"; }
idjudul() { baca hana-$1/notes.json | python3 -c "import json,sys; a=json.load(sys.stdin); print(next(n['id'] for n in a if n['title']=='$2'))"; }
# Ketik [teks] di catatan yang sedang terbuka (mode Teks), lalu kembali ke rak.
ketik_di_catatan() {
  sleep 4
  find_node "Centang" | grep -q . && tap_node "Sisipkan" 1
  tap_node "Teks" 2 || echo "TEKS TIDAK ADA"
  adb shell input tap $((W*50/100)) $((H*${2:-45}/100)); sleep 2
  adb shell input text "$1"; sleep 2
  balik 2; balik 3
}
catatan_baru() {
  adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
  ketik_di_catatan "$1"
}
buka() {
  adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id "$1" >/dev/null 2>&1
  ketik_di_catatan "$2" "${3:-55}"
}
rak() { balik 1; lihat "$1"; }

cfg() { uji_cfg "{\"root\":\"hana-$1\",\"awan\":true,\"manual\":true$2}"; }
# id catatan ke-k paling baru (0 = terbaru)
idbaru() { baca hana-$1/notes.json | python3 -c "import json,sys; a=sorted(json.load(sys.stdin), key=lambda n: -n['created']); print(a[$2]['id'])"; }
artid() { baca hana-$1/notes.json | python3 -c "import json,sys; a=json.load(sys.stdin); print(next((n['art'] for n in a if n.get('art')), ''))"; }
awan() { echo "-- awan:" | tee -a $OUT/hasil.txt; adb shell "run-as $PKG ls -l files/uji-awan" < /dev/null | awk '{print $5, $NF}' | tee -a $OUT/hasil.txt; }
karya() { echo "-- karya $1 ($2):" | tee -a $OUT/hasil.txt; adb shell "run-as $PKG ls -l files/karya-$1/$2" < /dev/null | awk '{print $5, $NF}' | tee -a $OUT/hasil.txt
  echo "   nama: $(baca karya-$1/$2/doc.json | python3 -c 'import json,sys; print(json.load(sys.stdin).get("name"))' 2>/dev/null)" | tee -a $OUT/hasil.txt; }
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
stiker() { echo "-- stiker $1:" | tee -a $OUT/hasil.txt; adb shell "run-as $PKG ls files/hana-$1/stickers" < /dev/null | tee -a $OUT/hasil.txt; }
adb push .github/uji/aset/stiker-uji.png /data/local/tmp/stk_uji1.png >/dev/null

# ---------- 1. A: satu stiker gambar, kirim ke awan ----------
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 6
perangkat A
adb shell "run-as $PKG sh -c 'mkdir -p files/hana-A/stickers && cp /data/local/tmp/stk_uji1.png files/hana-A/stickers/stk_uji1.png'" < /dev/null
perangkat A
sinkron A
awan
stiker A

# ---------- 2. B: terima stiker, tampil di menu Stiker ----------
perangkat B
sinkron B
stiker B
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE >/dev/null 2>&1
sleep 8
adb shell input tap 896 325; sleep 4
lihat menu-stiker-B
balik 2; balik 2; balik 2

# ---------- 3. B: hapus stiker, A ikut terhapus ----------
perangkat B
adb shell "run-as $PKG rm -f files/hana-B/stickers/stk_uji1.png" < /dev/null
sinkron B
awan
perangkat A
sinkron A
stiker A
adb logcat -d | grep -E "WInoteSync|FATAL EXCEPTION" -A3 | tail -40 > $OUT/logcat.txt
echo selesai | tee -a $OUT/hasil.txt

#!/usr/bin/env bash
# Perbaikan 0.1.174: kunci buku/catatan bisa dibuka lagi; font yang dihapus tidak kembali dari Google Drive.
#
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

# ---------------- bantuan ----------------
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
ketik1() { local s="$1" ch; for ((i=0; i<${#s}; i++)); do ch="${s:$i:1}"; [ "$ch" = " " ] && ch="%s"; adb shell "input text '$ch'"; sleep 0.3; done; sleep 1; }
pin() { ketik1 1234; adb shell input keyevent 66; sleep 4; }
tahan() { local p; p=$(find_node "$1"); [ -z "$p" ] && { echo "TIDAK KETEMU: $1" | tee -a $OUT/hilang.txt; return 1; }; set -- $p; adb shell input swipe $1 $2 $1 $2 1100; sleep 2; }
ke_rak() { for k in 1 2 3 4 5; do find_node "WInote" | grep -q . && return 0; balik 2; done; }
ada() { find_node "$1" | grep -q . && echo ya || echo TIDAK; }
adb shell svc power stayon true
adb shell settings put system screen_off_timeout 1800000

# ================= 1. kunci buku dan catatan =================
echo "== kunci" | tee -a $OUT/hasil.txt
adb shell locksettings set-pin 1234 | tee -a $OUT/hasil.txt
adb shell am start -W -a id.hananote.action.NEW_NOTE -n $PKG/id.hananote.MainActivity --es uji_nama Isibuku >/dev/null 2>&1
sleep 8
tap_node "Pensil" 1 || true
pena $((W*30/100)) $((H*45/100)) $((W*70/100)) $((H*48/100)) 2>/dev/null || adb shell input swipe $((W*30/100)) $((H*45/100)) $((W*70/100)) $((H*48/100)) 400
ke_rak
lihat rak
tahan "Buku Pertama"
tap_node "Kunci buku" 4
pin
echo "buku: $(baca hana/books.json | python3 -c "import json,sys; print([(b['title'], b.get('locked',False)) for b in json.load(sys.stdin)])")" | tee -a $OUT/hasil.txt
tap_node "Buku Pertama" 4
pin
lihat buku-sesudah-pin
echo "buku terbuka sesudah PIN (catatan Isibuku tampil): $(ada Isibuku)" | tee -a $OUT/hasil.txt
# Kunci juga catatannya, lalu buka.
tahan "Isibuku"
tap_node "Kunci catatan" 4
pin
tap_node "Isibuku" 4
pin
lihat catatan-sesudah-pin
echo "catatan terbuka sesudah PIN (alat Pensil tampil): $(ada Pensil)" | tee -a $OUT/hasil.txt
balik 3
# Kembali ke rak lalu buka buku lagi: diminta lagi; tombol Buka kunci di layar terkunci juga jalan.
ke_rak
tap_node "Buku Pertama" 4
balik 2; sleep 3
lihat layar-buku-terkunci
echo "layar buku terkunci tampil: $(ada "  Buka kunci")" | tee -a $OUT/hasil.txt
tap_node "  Buka kunci" 3
pin
echo "buku terbuka lewat tombol Buka kunci: $(ada Isibuku)" | tee -a $OUT/hasil.txt
ke_rak
tahan "Buku Pertama"
tap_node "Lepas kunci buku" 4
pin
echo "sesudah lepas: $(baca hana/books.json | python3 -c "import json,sys; print([(b['title'], b.get('locked',False)) for b in json.load(sys.stdin)])")" | tee -a $OUT/hasil.txt
adb shell locksettings clear --old 1234 | tee -a $OUT/hasil.txt

# ================= 2. font dihapus tidak kembali =================
echo "== font" | tee -a $OUT/hasil.txt
font() { echo "-- font $1: $(adb shell "run-as $PKG ls files/hana-$1/fonts" < /dev/null | tr '\n' ' ')" | tee -a $OUT/hasil.txt; }
perangkat A
adb shell "run-as $PKG sh -c 'mkdir -p files/hana-A/fonts && (cp /system/fonts/CutiveMono.ttf files/hana-A/fonts/CutiveMono.ttf || cp /system/fonts/DroidSansMono.ttf files/hana-A/fonts/CutiveMono.ttf)'" < /dev/null
sinkron A
awan
perangkat B
sinkron B
font B
# B menghapus font; sinkron B lalu A: font hilang di awan dan di A, tidak kembali di B.
adb shell "run-as $PKG rm -f files/hana-B/fonts/CutiveMono.ttf" < /dev/null
sinkron B
awan
font B
perangkat A
sinkron A
font A
perangkat B
sinkron B
font B
adb shell "run-as $PKG sh -c 'cat files/crash/* 2>/dev/null'" < /dev/null > $OUT/app-crash.txt
adb logcat -d -b crash > $OUT/crash.txt 2>&1
echo selesai | tee -a $OUT/hasil.txt

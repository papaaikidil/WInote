#!/usr/bin/env bash
# Dokumen Word: buka .docx dan .doc (dari rak dan dari "Buka dengan"), sunting teksnya, lalu simpan kembali ke Word.
# Hasil ekspor diambil untuk diperiksa (python-docx / LibreOffice).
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

baca() { adb shell "run-as $PKG cat files/$1" < /dev/null 2>/dev/null; }
taruh() { adb push "$1" /data/local/tmp/$2 >/dev/null; adb shell "run-as $PKG cp /data/local/tmp/$2 files/$2" < /dev/null; }
idbaru() { baca hana/notes.json | python3 -c "import json,sys; a=sorted(json.load(sys.stdin), key=lambda n: -n['created']); print(a[$1]['id'])"; }
catatan() { baca hana/notes.json | python3 -c "import json,sys; a=json.load(sys.stdin); [print('  ', n['title'], '|', n['id'][:8], '| hal', n.get('pages')) for n in sorted(a, key=lambda n: n['created'])]" | tee -a $OUT/hasil.txt; }
ekspor() {
  adb shell "run-as $PKG rm -f files/ekspor-selesai.txt files/ekspor.docx" < /dev/null
  adb shell "am start -n $PKG/id.hananote.MainActivity --es uji_ekspor_word $1" >/dev/null 2>&1
  local r=""
  for k in $(seq 1 40); do r=$(baca ekspor-selesai.txt); [ -n "$r" ] && break; sleep 2; done
  echo "ekspor $2: ${r:-TIDAK SELESAI}" | tee -a $OUT/hasil.txt
  adb exec-out run-as $PKG cat files/ekspor.docx > $OUT/$2.docx
  ls -la $OUT/$2.docx | tee -a $OUT/hasil.txt
}
geser_atas() { adb shell input swipe $((W/2)) $((H*80/100)) $((W/2)) $((H*20/100)) 400; sleep 2; }

adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 8
taruh .github/uji/word/contoh.docx contoh.docx
taruh .github/uji/word/contoh.doc contoh.doc
# ---------- 2. Buka .docx ----------
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.NEW_NOTE --es uji_word contoh.docx >/dev/null 2>&1
sleep 10
lihat docx-hal1
tap_node "Halaman berikutnya" 4 && lihat docx-hal2
tap_node "Halaman berikutnya" 4 && lihat docx-hal3
DX=$(idbaru 0)
echo "docx: $DX" | tee -a $OUT/hasil.txt
catatan
adb shell "run-as $PKG ls -la files/hana/notes/$DX" < /dev/null | tee -a $OUT/hasil.txt
baca hana/notes/$DX/word.json | tee -a $OUT/hasil.txt; echo | tee -a $OUT/hasil.txt
# ---------- 3. Sunting: ketik di paragraf pertama ----------
balik 2
adb shell am start -W -n $PKG/id.hananote.MainActivity -a id.hananote.action.OPEN_NOTE --es note_id "$DX" >/dev/null 2>&1; sleep 6
find_node "Centang" | grep -q . && tap_node "Sisipkan" 1
tap_node "Teks" 2 || echo "TEKS TIDAK ADA" | tee -a $OUT/hasil.txt
# Ketuk paragraf "Paragraf biasa dengan ..." (baris kedua halaman), lalu ketik di awalnya.
lihat sebelum-sunting
adb shell input tap $((W*45/100)) $((H*43/100)); sleep 2
adb shell input keyevent KEYCODE_MOVE_HOME; sleep 1
adb shell input text "DISUNTING%s"; sleep 2
lihat sesudah-sunting
balik 2
tap_node "Selesai" 2 || true
tap_node "Alat" 2 && tap_node "Ekspor" 3 && lihat dialog-ekspor
balik 2
balik 2; balik 3
# ---------- 4. Simpan kembali ke Word ----------
ekspor "$DX" hasil-docx
# ---------- 5. Buka .doc lama lewat "Buka dengan" (VIEW) ----------
adb shell am start -W -a android.intent.action.VIEW -d "file:///data/user/0/$PKG/files/contoh.doc" -t application/msword -n $PKG/id.hananote.MainActivity >/dev/null 2>&1
sleep 10
lihat doc-hal1
DC=$(idbaru 0)
echo "doc: $DC" | tee -a $OUT/hasil.txt
catatan
balik 2; balik 2
ekspor "$DC" hasil-doc
adb shell am start -W -n $PKG/id.hananote.MainActivity >/dev/null 2>&1; sleep 4
lihat rak-akhir
# Tombol "Buka dokumen Word…" di dialog catatan baru.
tap_node "Catatan baru" 3 && lihat dialog-catatan-baru
adb shell "run-as $PKG cat files/hana/crash.txt" < /dev/null > $OUT/crash.txt 2>/dev/null
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime|WInote|uji word|buka berkas" -A4 | tail -80 > $OUT/logcat.txt
echo selesai

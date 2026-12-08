#!/bin/bash
# Ambil berkas data untuk dikembangkan di luar runner (tanpa memakai emulator).
OUT=uji-hasil
mkdir -p $OUT
cd $OUT
for t in uthmani simple-clean; do
  curl -sSL -A "Mozilla/5.0" -o quran-$t.txt "https://tanzil.net/pub/download/index.php?marks=true&sajdah=true&rub=false&tatweel=true&quranType=$t&outType=txt-2&agree=true"
  ls -la quran-$t.txt; head -c 300 quran-$t.txt; echo; tail -c 600 quran-$t.txt; echo
done
curl -sSL -o ara-best.traineddata https://github.com/tesseract-ocr/tessdata_best/raw/main/ara.traineddata
ls -la ara-best.traineddata
gzip -9 ara-best.traineddata
ls -la > daftar.txt

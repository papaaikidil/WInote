# Lisensi WInote: panduan pemasangan

Lisensi berjalan per akun Google. Daftar pembeli ada di Google Sheet milik penjual; satu skrip kecil (Apps Script) di
Sheet itu memeriksa pembeli dan menandatangani jawabannya. Aplikasi hanya membawa kunci PUBLIK, jadi jawaban "aktif"
tidak bisa dipalsukan. Selama sewa lisensi (bawaan 30 hari) belum habis aplikasi jalan tanpa internet.

Semua nilai yang ditanam di aplikasi (tautan skrip, ID klien web, kunci publik, tautan beli) BUKAN rahasia. Satu-satunya
rahasia adalah **kunci rahasia (PRIVATE_KEY)**, yang hanya boleh ada di pengaturan skrip. Jangan menaruhnya di repo,
Sheet, atau tempat umum.

## 1. Google Sheet dan skrip
1. Buat Google Sheet baru (misalnya "Lisensi WInote"). Jangan dibagikan ke siapa pun.
2. Ekstensi → Apps Script. Hapus isi bawaan, tempel seluruh isi `lisensi/Kode.gs`, simpan.
3. Pilih fungsi `siapkan` → Jalankan (setujui izin). Ini membuat lembar "Lisensi" dengan judul kolom.
4. Project Settings (ikon roda gigi) → Script properties → tambahkan:
   - `PRIVATE_KEY` = isi berkas kunci rahasia (seluruh teks, dari `-----BEGIN PRIVATE KEY-----` sampai `END`)
   - `WEB_CLIENT_ID` = ID klien web dari langkah 2 di bawah
   - (opsional) `LEASE_DAYS` (bawaan 30), `MAX_DEVICES` (bawaan 2)
5. Deploy → New deployment → Web app. Execute as: **Me**. Who has access: **Anyone**. Salin URL yang berakhir `/exec`.

## 2. Klien web di Google Cloud
Di proyek Google Cloud "WInote" yang sama dengan sinkron Drive: APIs & Services → Credentials → Create credentials →
OAuth client ID → tipe **Web application**. Salin **Client ID**-nya (berakhiran `.apps.googleusercontent.com`).
(Klien Android untuk Drive yang sudah ada tetap dipakai; layar masuk lisensi memakai keduanya.)

## 3. Isi nilai di aplikasi
Di `app/src/main/res/values/lisensi.xml` isi `license_server_url` (URL `/exec`), `license_web_client_id`, dan
`license_buy_url` (tautan WhatsApp/Trakteer untuk membeli, boleh kosong). `license_public_key` sudah terisi
(pasangan dari kunci rahasia). `license_trial_days` (0 = tanpa masa coba). Bila server atau ID klien kosong, lisensi mati
dan aplikasi terbuka seperti biasa. APK debug tidak pernah dikunci.

## 4. Setiap ada pembeli
Tambah satu baris di lembar "Lisensi": Email (akun Google yang akan dipakai di aplikasi), Tanggal bayar, Paket, Status
`aktif`. Kolom Maks perangkat boleh kosong (memakai `MAX_DEVICES`). Kolom Perangkat dan Terakhir cek diisi otomatis.
- Refund/cabut: ubah Status jadi `dicabut`; berlaku saat aplikasi pembeli memperbarui sewanya (paling lama 30 hari).
- Ganti perangkat: hapus baris perangkat lama di kolom Perangkat (kolom F); pembeli lalu masuk di perangkat baru.
- Email pembeli sering berbeda dari akun Google-nya: saat pembelian, minta email Google yang dipakai. Titik dan `+tag`
  pada Gmail disamakan otomatis.

## Batas yang perlu diketahui
- Pemeriksaan di aplikasi bisa ditembus orang yang membongkar APK; ini mencegah APK dibagikan ke teman, bukan peretas.
- Sewa lisensi disimpan di perangkat dan diperbarui lewat internet: pembeli yang offline lebih dari sewanya perlu masuk
  lagi saat online. Pengingat tampil 14 hari sebelum habis.
- Kuota Apps Script cukup untuk ratusan sampai ribuan pembeli. Bila jauh lebih ramai, pindahkan daftar ke Firebase;
  aplikasi tidak perlu berubah selain alamat server.

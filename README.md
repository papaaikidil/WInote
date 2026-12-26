# WInote

(Sebelumnya bernama Hana Note.)

Aplikasi catatan tulis tangan untuk Android, dibuat khusus untuk tablet dan HP.

## Memasang di tablet

1. Buka halaman **Releases** repository ini dari browser tablet.
2. Unduh file `HanaNote-…apk` versi terbaru.
3. Buka file tersebut. Kalau Android meminta izin, izinkan browser untuk memasang aplikasi.
4. Versi berikutnya dipasang dengan cara yang sama dan menimpa versi lama. Catatan tetap aman.

## Tahap 1 (sekarang)

- Rak buku: catatan dikelompokkan dalam buku dengan sampul berwarna
- Satu catatan bisa berisi banyak halaman
- Ukuran kertas A4, A5, B5, F4, Letter, Persegi; tegak atau mendatar
- Pola kertas polos, bergaris, kotak, titik; lima warna kertas
- Alat tulis: pena, pensil, kuas, spidol, stabilo, penghapus; mengikuti tekanan pena
- Tombol pada pena aktif berfungsi sebagai penghapus sementara
- Telapak tangan diabaikan saat menulis dengan pena
- Tersimpan otomatis di perangkat, berjalan penuh tanpa internet
- Tampilan tablet dan HP dibedakan
- **Ubah jadi teks:** tulisan tangan bahasa Indonesia dibaca per baris di perangkat. Hasilnya bisa
  dikoreksi, disalin, dibagikan, atau menggantikan coretan di halaman (pilih baris mana saja).
  Kamusnya diunduh sekali saat ada internet, setelah itu bekerja offline.

## Tahap 2

- **Sisipkan:** gambar dari galeri, link website, stiker catatan (bisa ditulisi), dan tabel
- **Pilih:** ketuk benda untuk memilih, geser untuk memindahkan, tarik sudut untuk mengubah ukuran;
  tulisan di atas stiker, tabel, atau gambar ikut pindah bersamanya
- **Bentuk:** garis, panah, kotak, lingkaran, segitiga
- **Penggaris:** geser dengan satu jari, putar dengan dua jari; goresan di dekat tepinya jadi lurus
- **Tampilan:** enam warna utama, mode terang/gelap, dan gaya huruf judul

## Tambahan 0.1.8 ke atas

- **Teks otomatis:** aktifkan "Otomatis" (tablet) atau menu ⋮ → Teks otomatis (HP). Setelah jeda
  sekitar satu detik, tulisan tangan langsung berubah jadi teks ketik; tulisan di baris yang sama
  disambung ke teks sebelumnya.
- **Stiker:** setelah ditempel langsung bisa ditulisi pena; pilih stiker lalu "Isi teks" untuk teks ketik.
- **Teks dan font:** Sisipkan → Teks, dengan pilihan font, ukuran, dan warna. Font sendiri (.ttf/.otf)
  bisa ditambahkan dari dialog teks atau dari Tampilan di rak buku.

## Tambahan 0.1.13 ke atas

- **Teks otomatis lebih tepat:** baris ditentukan dari garis kertas dan "badan" huruf, jadi ekor huruf
  g, j, y tidak lagi terlepas. Pengenal diberi tinggi satu baris (bukan setinggi tulisan), sehingga
  huruf kecil tidak terbaca huruf besar. Teks sebelumnya dikirim sebagai konteks, spasi antarkata
  mengikuti tebakan pengenal dan jarak tulisan, dan teks hasil ubah duduk tepat di garis tulisan.
  Teks berubah setelah pena diangkat menjauh; selama pena masih melayang, aplikasi menunggu sebentar.
- **Gambar:** pilih gambar lalu "Putar" (90°), "Balik" (kiri-kanan atau atas-bawah), atau "Potong".
  Seret lingkaran di atas gambar untuk memutar bebas (menempel tiap 15°).
- **Stiker:** bisa diputar dengan lingkaran yang sama atau tombol "Putar"; tulisan di atasnya ikut berputar.

## Tambahan 0.1.14 ke atas

- **Ekspor:** menu ⋮ → Ekspor. PNG atau JPG (halaman ini atau semua halaman), dan Word (.docx) berisi
  teks yang bisa diedit beserta gambar tiap halaman. Bisa disimpan ke folder pilihan atau dibagikan.
- **Stiker gambar:** Sisipkan → Stiker → Tambah, pilih gambar dari galeri sekali, lalu tinggal ketuk
  untuk menempelkannya. Gambar di halaman juga bisa disimpan lewat "Jadikan stiker".
- **Kuas cat air:** sapuan transparan berlapis dengan tepi lebih pekat dan butiran kertas; berada di
  bawah tulisan, jadi bisa dipakai mewarnai latar.
- **Tanggal & kalender:** Sisipkan → Tanggal & kalender. Pilih tanggal (atau "Hari ini") dengan beberapa
  gaya tulisan, atau tempel kalender satu bulan yang tiap kotaknya bisa ditulisi.
- **Cari:** ikon kaca pembesar di rak buku mencari judul, teks ketik, isi stiker, dan tulisan tangan.
- **Bahasa tulisan:** menu ⋮ → Bahasa tulisan. Otomatis membaca dengan kamus Indonesia dan Inggris lalu
  memilih yang paling cocok (kamus Inggris diunduh sekali di latar).

## Tahap berikutnya

4. Sinkron Google Drive dan Google Calendar

## Merakit sendiri

Setiap perubahan di cabang `main` dirakit otomatis oleh GitHub Actions (lihat
`.github/workflows/rakit-apk.yml`). Untuk merakit di komputer: buka folder ini di
Android Studio, lalu jalankan `gradle :app:assembleRelease`.

Repository ini **publik**, jadi kunci tanda tangan tidak disimpan terbuka. Kunci (dan kata sandinya) ada di
`app/kunci.enc`, terenkripsi AES-256; alur rakit membukanya dengan rahasia GitHub Actions **KUNCI_RAKIT**.
Kunci yang sama dipakai di setiap versi supaya pembaruan bisa dipasang menimpa versi lama. Tanpa rahasia itu,
rakitan lokal memakai kunci debug (tidak bisa menimpa APK rilis).

## Tambahan 0.1.15 ke atas

- **Perataan teks:** pilih teks (atau stiker berisi teks), lalu ketuk salah satu dari empat tombol:
  rata kiri, tengah, kanan, atau kanan-kiri. Pil kecil di sisi kiri dan kanan kotak teks mengubah
  lebarnya tanpa mengubah ukuran huruf.
- **Hapus latar gambar:** pilih gambar → "Hapus latar". Cara otomatis mengenali objek utama
  (komponennya diunduh sekali lewat Layanan Google Play); cara "Latar polos" bekerja tanpa internet
  untuk latar satu warna, dengan pengatur kepekaan. Bisa diurungkan.
- **Mind map:** Sisipkan → Mind map. Ketuk ide untuk memilih, ketuk dua kali untuk mengisi teks,
  "+ Cabang" dan "+ Sejajar" untuk menambah, seret untuk memindahkan, "Rapikan" untuk menyusun ulang.
  Mind map di halaman bisa digeser, diperbesar, ditulisi, dan dibuka lagi lewat "Ubah mind map".

## Tambahan 0.1.16 ke atas

- **Bilah fitur di atas:** semua fitur dalam satu baris berlabel yang bisa digeser: Sisipkan, Suara,
  Tulisan, Alat, dan Halaman. Ketuk judul kelompok untuk menyembunyikan atau menampilkan tombolnya.
- **Suara jadi teks:** "Dikte" mengubah ucapan langsung jadi teks (Indonesia atau Inggris, memakai
  layanan pengenal suara Google di perangkat). "Rekam" menyimpan rekaman yang bisa diputar di halaman;
  pilih rekaman lalu "Ubah jadi teks" (Android 13 ke atas, bila layanan pengenal suaranya mendukung).
- **Bayangan gambar:** pilih gambar → "Bayangan": Timbul, Melayang, atau Tegas, dengan pengatur tinggi,
  kelembutan, dan kepekatan. Gambar tembus pandang berbayang sesuai bentuknya.
- **Huruf besar otomatis:** awal kalimat dari tulisan tangan, dikte, dan keyboard otomatis berhuruf besar.
  Bisa dimatikan lewat tombol "Huruf besar".

## Tambahan 0.1.18 ke atas

- **Ekspor PDF:** menu Ekspor → PDF. Satu berkas berisi halaman ini atau semua halaman, seukuran kertasnya;
  tulisan tetap tajam saat diperbesar atau dicetak.
- **Daftar halaman bergambar:** daftar halaman di kiri (tablet) dan lembar Halaman (HP) menampilkan isi
  tiap halaman secara samar, jadi halaman yang dicari mudah dikenali.

## Tambahan 0.1.19 ke atas

- **Coretan tidak lagi menempel sendiri ke stiker:** tulisan hanya ikut pindah bersama stiker, gambar, atau
  tabel bila ditulis di atasnya *setelah* benda itu ada. Coretan lama yang kebetulan tertutup stiker baru
  tetap bebas. Catatan lama tetap seperti sebelumnya.
- **Poin dan penomoran:** pilih teks (atau stiker berisi teks) lalu ketuk tombol poin (•) atau nomor (1. 2. 3.);
  ketuk lagi untuk melepas. Di kolom ketik, Enter langsung membuat butir berikutnya, dan Enter di butir kosong
  mengakhiri daftar. Butir yang panjang terlipat rapi sejajar isinya.
- **Ganti latar halaman:** Kertas → Latar. Pilih polos, tekstur kertas (daur ulang, kraft, linen, cat air,
  perkamen, kanvas, washi, karton hitam), atau gambar dari perangkat (memenuhi halaman). Bisa untuk halaman
  ini atau semua halaman, dan ikut terekspor.
- **Urutan objek seperti Canva:** pilih benda atau teks → "Urutan": Paling depan, Maju, Mundur, Paling
  belakang. Tulisan di atas stiker ikut lapisan stikernya.
- **Pilih banyak dan kelompok:** di mode Pilih, seret di tempat kosong untuk memilih banyak objek sekaligus
  (termasuk tulisan tangan). "Kelompokkan" menjadikannya satu kelompok yang selalu terpilih dan bergeser
  bersama; "Pisahkan" melepasnya lagi. Pilihan banyak bisa digeser, diubah ukurannya, diduplikat, dan dihapus.

## Tambahan 0.1.22 ke atas

- **Coretan tidak pernah menempel otomatis:** tulisan yang ditulis di atas gambar, stiker, atau tabel tetap berdiri
  sendiri. Supaya bergerak bersama, pilih keduanya lalu "Kelompokkan".
- **Urutan lapisan untuk semua objek:** gambar, stiker, teks ketik, dan coretan berbagi satu urutan. Pilih objek
  (atau seret kotak untuk memilih tulisan tangan) → "Urutan": Paling depan, Maju, Mundur, Paling belakang. Maju dan
  Mundur melewati satu objek yang bertumpuk; satu tulisan tangan yang ditulis berurutan dilewati sekaligus.
- **Stabilo dan cat air** hanya menggelapkan kertas, jadi tulisan yang tertimpa tetap pekat di lapisan mana pun.
- Fitur Google Drive dilepas dulu.

## Tambahan 0.1.23 ke atas

- **Atur tabel:** pilih tabel → "Atur tabel". Ubah jumlah baris dan kolom, seret garis di gambar tabel untuk mengatur
  lebar kolom dan tinggi baris, "Samakan kolom/baris", dan nyalakan atau matikan baris judul berwarna. Bisa diurungkan.
- **Emoji:** Sisipkan → Emoji. Daftar emoji lengkap per kategori seperti di WhatsApp (smiley & orang, hewan, makanan,
  aktivitas, perjalanan, benda, simbol, bendera), "Terakhir dipakai", pencarian (bahasa Indonesia atau Inggris), dan
  warna kulit dengan tekan lama. Emoji masuk sebagai teks besar yang bisa digeser, diperbesar, dan diurutkan.
  Data emoji dari [unicode-emoji-json](https://github.com/muan/unicode-emoji-json) (MIT).
- **Cadangan:** ikon cadangan di rak buku. Pilih folder di tablet; cadangan otomatis dibuat saat aplikasi ditinggalkan
  bila ada perubahan (harian atau mingguan), dan hanya beberapa cadangan terakhir yang disimpan. "Simpan cadangan ke…"
  untuk menyimpan ke Google Drive atau tempat lain, dan "Pulihkan dari cadangan…" untuk mengembalikan catatan (tidak ada
  yang dihapus; yang lebih baru di cadangan menggantikan yang lama).

## Tambahan 0.1.24 ke atas

- **Penghapus sebagian:** pilih penghapus → "Sebagian" (bawaan) hanya menghapus bagian goresan yang tersapu;
  "Goresan utuh" seperti sebelumnya. Satu sapuan = satu langkah urung.
- **Laso:** di mode Pilih, lingkari tulisan atau objek untuk memilihnya (mulai dari tempat kosong atau dari atas
  tulisan). Ketukan saja di tulisan memilih goresan itu. Pilihan bisa diganti warnanya lewat "Warna".
- **Salin, potong, tempel:** pilih lalu "Salin" atau "Potong"; buka halaman atau catatan lain lalu ketuk "Tempel"
  (di bilah Sisipkan, atau tombol Tempel di mode Pilih). Gambar dan rekaman ikut tersalin.
- **PDF:** Catatan baru → "Buka PDF untuk ditulisi…" menjadikan tiap halaman PDF satu halaman yang bisa ditulisi;
  di editor, Halaman → "Impor PDF" menambahkan halaman PDF setelah halaman ini. Ikut terekspor dan tercadangkan.
- **Daftar centang:** Sisipkan → "Centang", atau tombol daftar centang di teks. Ketuk kotaknya dengan pena atau jari
  untuk mencentang; yang selesai dicoret. Enter membuat butir baru.
- **Templat halaman:** di pilihan pola kertas: Daftar tugas, Agenda harian, Mingguan, Rapat, dan Cornell.

## Tambahan 0.1.27 ke atas

- **Kuas penghapus halus:** pilih penghapus → "Kuas halus", lalu kekuatan Tipis, Sedang, atau Kuat. Sapuannya
  memudarkan apa pun di bawahnya (tulisan, cat air, stabilo, gambar, teks) dengan tepi bergradasi; makin ditekan
  atau makin sering disapu, makin bersih. Kertas dan latarnya tidak ikut terhapus. Bekas sapuan ikut urutan lapisan
  (objek yang ditaruh di atasnya tidak terhapus), ikut terpilih dengan laso, dan bisa diurungkan.

## Tambahan 0.1.29 ke atas

- **Penghapus untuk gambar:** pilihan "Termasuk gambar" (menyala bawaan) di penghapus Sebagian dan Goresan utuh.
  "Sebagian" mengosongkan bagian gambar yang tersapu (gambar disimpan ulang sebagai PNG tembus pandang, bentuknya
  ikut putaran, balikan, dan potongan gambar); "Goresan utuh" menghapus gambar yang tersentuh. Bisa diurungkan.
  Matikan pilihan ini bila hanya ingin menghapus tulisan di atas gambar. Kuas halus sejak awal ikut memudarkan gambar.
- **Penghapus lebih ringan (0.1.31):** daerah yang digambar ulang hanya sekitar jejak penghapus (bukan seluruh
  goresan yang terpotong), sekali per bingkai layar; cat air digambar dengan satu kali pengaburan per sapuan.
- **Penghapus lebih ringan (0.1.30):** saat menghapus, hanya bagian halaman yang tersapu yang digambar ulang (bukan
  seluruh halaman), titik sentuh yang terlalu rapat digabung, goresan yang jauh dilewati tanpa hitungan berat, dan
  penyimpanan dijadwalkan sekali saat pena diangkat.

## Tambahan 0.1.32 ke atas

- **Layar penuh untuk menulis:** tombol ⛶ di bilah atas menyembunyikan semua bilah (judul, fitur, alat, daftar halaman,
  bilah status Android). Tinggal satu bilah alat kecil yang melayang: keluar layar penuh, urungkan/ulangi, semua alat
  tulis, bentuk, dan pilih. Ketuk alat yang sedang aktif untuk warna dan ketebalan; tombol ⇕ mengecilkan bilah jadi
  satu tombol. Tombol kembali juga keluar dari layar penuh.

## Tambahan 0.1.33 ke atas

- **Geser untuk ganti halaman:** sapu halaman ke kiri untuk halaman berikutnya, ke kanan untuk halaman sebelumnya
  (dengan jari; bila jari dipakai menulis, sapu dengan dua jari). Saat halaman diperbesar, geser dulu sampai tepi lalu
  sapu lagi. Pena tetap menulis seperti biasa.
- **Animasi membalik halaman:** saat pindah halaman (sapuan, tombol ◀ ▶, atau tambah halaman), halaman lama terangkat
  dan terbalik ke kiri seperti lembaran buku, dengan bayangan; mundur ke halaman sebelumnya membaliknya kembali.

## Tambahan 0.1.34 ke atas

- **Laporan galat:** bila aplikasi tertutup sendiri, penyebabnya beserta langkah-langkah terakhir sebelum galat disimpan
  di tablet. Saat aplikasi dibuka lagi muncul tawaran **Bagikan laporan** atau **Salin teks laporan**, tinggal tempel
  ke obrolan dengan Claude. Semua laporan juga bisa dilihat di **Tampilan → Laporan galat…**. Tidak ada yang dikirim
  otomatis. Galat yang tidak menutup aplikasi (misalnya ekspor atau cadangan gagal) ikut dicatat.
- **Urutkan halaman:** seret pegangan ⋮⋮ di pojok gambar kecil halaman (daftar halaman di samping pada tablet, atau
  lembar Halaman pada HP) ke posisi baru; daftarnya bergulir sendiri bila diseret ke tepi. Tahan gambar kecil halaman
  untuk **Pindah ke sebelumnya/sesudahnya** dan **Jadikan halaman pertama/terakhir**.
- **Perbaikan:** urungkan/ulangi tepat setelah menghapus sebagian gambar kini menunggu penyimpanan gambar selesai
  supaya urutannya benar, dan langkah dari halaman lama tidak lagi masuk ke riwayat halaman baru bila halaman
  diganti saat gambar masih disimpan.

## Tambahan 0.1.35 ke atas

- **Jadi teks lewat pilihan:** ketuk **Jadi teks**, lalu lingkari tulisan tangan yang ingin diubah dengan pena;
  begitu dilingkari, tulisan langsung dibaca dan hasilnya bisa dikoreksi sebelum dipakai. Ada juga pilihan
  **Semua di halaman** dan **Batal** di bilah petunjuknya. Bila tulisan sudah dipilih (laso atau alat pilih),
  tombol **Jadi teks** muncul di bilah pilihan. Setelah selesai, alat kembali ke pena.
- **Membalik halaman seperti kertas:** saat pindah halaman, pojok kanan bawah terangkat lebih dulu lalu
  lembarannya menggulung melengkung ke kiri, dengan bayangan di halaman bawahnya, kilau di lengkungan, dan
  punggung kertas yang memperlihatkan isi samar terbalik. Mundur ke halaman sebelumnya memutar gerakan ini.
  (Android 10 ke atas; Android 8–9 tetap memakai animasi lama.)

## Tambahan 0.1.36 ke atas

- **Urutkan buku dan catatan dengan diseret:** tahan buku (di rak) atau catatan sampai sedikit terangkat, lalu geser
  ke posisi baru; tempat tujuannya ditandai garis warna dan daftarnya bergulir sendiri bila diseret ke tepi.
  Tahan lalu lepas tanpa digeser tetap membuka menu seperti biasa. Halaman di daftar halaman editor juga bisa
  ditahan lalu digeser (pegangan ⋮⋮ di pojoknya tetap ada).
- **Urutan catatan:** semula catatan diurutkan menurut yang terakhir diubah. Begitu catatan di sebuah buku diseret,
  buku itu memakai urutan sendiri; kembalikan lewat **Urutkan: terakhir diubah** (tablet: di samping "Ubah buku";
  HP: menu ⋮ buku).
- **Sematkan (pin):** tahan buku atau catatan → **Sematkan di depan/di atas**. Yang disematkan selalu paling depan
  (bertanda pin), dan hanya bisa diurutkan di antara yang disematkan. **Lepas sematan** untuk mengembalikannya.

## Tambahan 0.1.37 ke atas

- **Tampilan rak baru:** layar depan berupa kisi sampul buku (3 kolom di tablet tegak, 2 di HP, lebih banyak saat
  tablet mendatar) dengan judul di bawah sampul, tombol bulat **+** untuk buku baru, dan cari/cadangan/tampilan di
  bilah atas. Ketuk buku untuk membuka kisi catatannya dengan susunan yang sama (gambar halaman pertama, judul dan
  tanggal di bawahnya). Tombol kembali membawa ke rak. Tablet dan HP kini memakai susunan yang sama.
- **Gambar sampul:** **Ubah nama & sampul** (tahan buku, atau menu ⋮ di dalam buku) → **Pilih dari galeri…** untuk
  memakai foto atau gambar apa pun sebagai sampul; **Pakai warna saja** untuk kembali ke sampul warna. Gambar
  sampul ikut tersimpan di cadangan.

## Tambahan 0.1.38 ke atas

- **Keyboard muncul tanpa tersendat:** saat menyunting teks (bilah "Perbaiki teks"), halaman tidak lagi digambar
  ulang penuh di setiap bingkai animasi keyboard. Selama keyboard naik/turun gambar halaman yang sudah ada digeser
  saja, lalu digambar ulang sekali setelah keyboard berhenti, sehingga keyboard dan bilah teks naik mulus.

## Tambahan 0.1.39 ke atas

- **Bagian yang dihapus tetap hilang:** bekas kuas penghapus halus kini menempel pada coretan, teks, atau gambar
  yang disapunya, bukan tertinggal di halaman. Jadi bila objeknya digeser, diperbesar, diputar, dibalik, dipotong,
  disalin, atau diduplikat, bagian yang sudah dihapus ikut terbawa dan tidak muncul lagi. Bekas penghapus di
  catatan lama otomatis dipindahkan ke objek yang dihapusnya saat halaman dibuka. Urungkan tetap bisa
  mengembalikan bagian yang terhapus.

## Tambahan 0.1.40 ke atas

- **Salin–tempel lewat tahan tekan:** tahan objek (coretan, teks, gambar, atau pilihan laso) sampai bergetar,
  lalu muncul pilihan **Salin · Potong · Tempel · Duplikat · Hapus** di atas jari. Tahan tempat kosong untuk
  **Tempel**: isinya ditaruh tepat di titik yang ditahan (bisa di halaman atau catatan lain). Saat menulis dengan
  pena, tahan dengan jari; di mode pilih, bisa dengan pena atau jari. Tombol Salin/Potong/Tempel yang selalu tampil
  di bilah sudah dihapus supaya bilah lebih ringkas.

## Tambahan 0.1.41 ke atas

- **Bilah alat tidak berkedip:** bilah atas, bilah alat, dan daftar halaman tidak lagi hilang sesaat saat halaman
  digeser dengan jari atau saat tata letak berubah (kanvas tidak lagi menggambar keluar dari kotaknya).
- **Bilah fitur bertinggi tetap:** membuka atau menutup kelompok (Sisipkan, Suara, Tulisan, Alat, Halaman) hanya
  melebar/menyempit ke samping dengan animasi halus; kanvas di bawahnya tidak ikut bergeser.
- **Membalik halaman mengikuti jari:** geser halaman ke samping dengan jari; pojok lembaran terangkat dan mengikuti
  jari (naik-turunnya jari juga memiringkan lipatan). Lepas setelah cukup jauh atau sentakkan untuk menyelesaikan
  membalik; lepas lebih awal untuk mengembalikannya. Halaman sebelum dan sesudahnya dimuat di latar supaya siap
  dibalik.

## Tambahan 0.1.42 ke atas

- **Daftar halaman tidak berkedip:** memilih halaman di daftar kiri tidak lagi membuat semua gambar kecil hilang lalu
  muncul memudar. Daftarnya hanya digulir bila halaman yang dipilih tidak tampil utuh, dan secukupnya saja. Hal yang
  sama berlaku untuk kisi buku dan catatan di rak.

## Tambahan 0.1.43 ke atas

- **Tombol tidak tampak aktif sendiri:** tombol di bilah alat (misalnya Kuas halus / Sebagian / Goresan utuh, alat
  tulis, warna, dan kelompok fitur) tidak lagi menyimpan sorotan "pena melayang" atau fokus. Sebelumnya, bila pena
  melayang di atas tombol lalu pindah ke kanvas, tombolnya bisa tetap tersorot abu-abu seperti sedang aktif.
  Sekarang tombol hanya tampak aktif bila memang dipilih.

## Tambahan 0.1.44 ke atas

- **Ketuk dua jari = urungkan, tiga jari = ulangi:** ketuk kanvas sebentar dengan dua (atau tiga) jari sekaligus,
  tanpa digeser. Muncul tulisan kecil "Urungkan"/"Ulangi" di atas kanvas sebagai tanda. Menggeser, memperbesar,
  menulis dengan pena, atau telapak tangan yang menempel tidak dihitung sebagai ketukan.

## Tambahan 0.1.45 ke atas

- **Ketuk tiga jari (ulangi) di tablet Xiaomi/HyperOS:** sistem tablet seperti ini memakai sentuhan tiga jari untuk
  tangkapan layar dan merebut sentuhannya, sehingga aplikasi hanya menerima "batal". Kini keadaan itu juga dikenali
  sebagai ketukan tiga jari. Batas waktu ketukan juga dilonggarkan (jari boleh mendarat dan diangkat lebih santai).

## Tambahan 0.1.46 ke atas (penyetelan untuk Xiaomi Pad 7)

- **Layar 144 Hz:** aplikasi meminta laju layar tertinggi yang didukung tablet. Tanpa ini HyperOS sering menjalankan
  aplikasi pada 60 Hz, sehingga tulisan terasa tertinggal di belakang pena.
- **Ujung tulisan menempel pada pena:** saat menulis dengan pena atau kuas memakai stylus, aplikasi memperkirakan ke
  mana pena bergerak dan menggambar ekor pendek di depannya. Jeda antara pena dan tinta jadi jauh lebih kecil. Saat
  pena berhenti, ekor itu langsung hilang.
- **Foto dan PDF tidak lagi menahan layar:** foto dan halaman PDF dibaca di latar belakang. Selama belum siap,
  dipakai versi yang sudah ada (atau kertas polos sesaat), lalu bagian itu saja yang digambar ulang begitu siap.
  Gambar yang siap saat sedang menulis ditunda sampai goresannya selesai, jadi menulis tidak pernah tersendat.
- **Halaman sebelah disiapkan lebih dulu:** foto dan halaman PDF di halaman sebelum/sesudahnya ikut disiapkan, jadi
  membalik halaman langsung tampil.
- **Lebih sedikit menggambar ulang:** urungkan/ulangi, menyunting teks, mengangkat pilihan, dan bekas kuas penghapus
  kini hanya menggambar ulang bagian yang berubah, bukan seluruh halaman.
- **Memori tetap lega di catatan tebal:** hanya isi sekitar 14 halaman yang terakhir dibuka yang dipegang di memori
  (halaman yang sedang dibuka dan sebelahnya selalu tetap). Ini mengurangi jeda akibat pembersihan memori.

## Tambahan 0.1.48 ke atas

- **Kertas tidak lagi terpotong saat digeser atau diperbesar:** sebelumnya yang bergerak hanya gambar layar terakhir,
  jadi bagian halaman yang baru masuk layar kosong abu-abu sampai jari diangkat. Kini seluruh halaman disiapkan di
  latar sebagai alas, sehingga bagian yang masuk layar langsung tampil berisi. Pada ukuran pas-lebar alas ini
  setajam layar; saat sangat diperbesar, bagian yang baru masuk sedikit kurang tajam sesaat.
- **Tidak tersendat saat jari diangkat:** gambar tajam untuk posisi baru dibuat di latar sementara gambar lama tetap
  tampil mengikuti posisi baru, lalu ditukar begitu siap. Menulis atau menghapus sebelum siap langsung memakai cara
  lama (digambar seketika), jadi coretan tidak pernah hilang sesaat.

## Tambahan 0.1.52 ke atas: menyunting langsung di halaman

- **Teks diketik langsung di kertas** (seperti di Canva): tidak ada lagi kolom ketik atau jendela tersendiri. Ketuk
  teks, kursor muncul tepat di huruf yang diketuk dan keyboard terbuka. Ketuk di dalam teks untuk memindahkan
  kursor, ketuk dua kali untuk memilih satu kata, seret untuk memilih beberapa huruf.
- **Bilah alat kecil melayang di dekat teks:** huruf, ukuran (− / +), warna, perataan, daftar, Salin, Potong, Tempel,
  Pilih semua, dan Selesai. Bacaan lain hasil ubah tulisan tangan ("Mungkin:") juga di sini.
- **Sisipkan teks dan daftar centang** langsung membuat kotak teks di halaman yang siap diketik. Bila tidak diisi,
  kotaknya hilang sendiri.
- **Isi stiker** juga diketik langsung di atas stikernya.
- **Mind map disunting di halaman**, tidak lagi di layar terpisah. Sisipkan mind map → langsung muncul di halaman dan
  ide utamanya siap diketik. Ketuk ide untuk memilih, ketuk lagi untuk mengetik di dalamnya, seret ide untuk
  memindahkan (cabangnya ikut; seret ide utama untuk memindahkan seluruh mind map). Enter = ide berikutnya.
  Bilah alat di dekat ide: Ketik, + Cabang, + Sejajar, Warna, Hapus, Rapikan, Selesai.
- Selesai dengan mengetuk di luar, tombol Selesai, tombol kembali, atau menurunkan keyboard. Tiap langkah bisa
  diurungkan.

## Tambahan 0.1.53 ke atas

- **Membalik halaman tidak berkedip lagi:** gelap-terang gulungan kertas dulu digambar sebagai lapisan terpisah yang
  di tablet ini kadang ikut tampil kadang tidak, sehingga punggung kertas tampak berkedip. Kini gelap-terangnya
  menyatu dengan gambar kertasnya (satu kali gambar), jadi stabil dan sedikit lebih ringan.
- **Foto dan PDF tidak muncul belakangan saat halaman dibalik atau baru dibuka:** gambar yang belum siap dibuka saat
  itu juga, jadi halaman langsung tampil lengkap tanpa kedipan.

## Tambahan 0.1.54 ke atas

- **Membalik halaman langsung mengikuti jari:** puncak gulungan kertas kini tepat di bawah jari, jadi lembaran
  bergerak bersama jari sejak awal (dulu bergerak setengah kecepatan jari dan mulai dari tepi kertas, sehingga
  terasa tertinggal). Saat mulai, lembaran menyusul jari dengan cepat dan mulus.
- **Tanpa jeda saat mulai membalik:** halaman sebelah dan halaman ini sudah digambar lebih dulu di latar, jadi saat
  jari mulai membalik tidak ada lagi yang perlu digambar atau disalin (dulu bisa tertahan sepersekian detik).
  Bila belum siap (misalnya baru saja menulis lalu langsung membalik), dipakai cara lama.

## Tambahan 0.1.55 ke atas

- **Simpan ke Google Keep:** di jendela Ekspor ada tombol "Simpan ke Google Keep". Catatan baru langsung dibuka di Keep:
  judulnya nama catatan, isinya teks ketik dan tulisan tangan yang terbaca jadi teks, ditambah gambar halaman (halaman
  ini atau semua halaman, sesuai pilihan). Google tidak menyediakan sambungan langsung ke Keep untuk akun pribadi, jadi
  ini lewat fitur berbagi Android: setiap kali dikirim jadi catatan baru di Keep, dan perubahan di Keep tidak kembali
  ke Hana Note.
- Bila Keep belum terpasang, muncul pilihan aplikasi lain untuk menyimpan gambarnya.

## Tambahan 0.1.56 ke atas

- **Putar halaman dengan dua jari:** letakkan dua jari lalu putar seperti memutar kertas di meja. Supaya mencubit
  biasa (perbesar/perkecil) tidak ikut memiringkan, halaman baru berputar setelah jari jelas diputar. Saat jari
  dilepas dekat posisi tegak (atau kelipatan 90°), halaman otomatis lurus.
- **Geser kertas ke kanan, kiri, atas, atau bawah dengan dua jari:** kertas boleh dibawa jauh dari tengah layar,
  jadi pinggir kanan, kiri, atau bawah kertas bisa ditaruh di tempat yang nyaman untuk ditulisi. Geser satu jari
  ke atas-bawah juga boleh melewati ujung kertas sedikit.
- **Tombol "Luruskan"** muncul di pojok kiri atas kanvas saat halaman miring atau digeser jauh: ketuk untuk
  mengembalikannya tegak di tengah (ukuran perbesaran tetap).
- Sapuan satu jari ke samping tetap membalik halaman. Saat halaman sedang miring, sapuan tidak membalik halaman;
  luruskan dulu, atau pakai tombol panah halaman. Ganti halaman selalu dimulai dalam posisi tegak.

## Tambahan 0.1.57 ke atas

- **Jadi teks langsung tersambung:** tulisan tangan yang dipilih langsung berubah jadi SATU teks ketik yang
  bersambung di tempat tulisannya, tanpa jendela daftar baris dan centang. Baris-baris disambung jadi kalimat
  (kata yang terpotong tanda hubung di ujung baris disatukan lagi); hanya jarak kosong yang lebar antar-paragraf
  dan awal butir daftar yang jadi baris baru. Selama dibaca, muncul tanda kecil "Membaca tulisan…" dengan tombol
  Batal. Hasilnya bisa langsung diketuk untuk diperbaiki, dan urungkan mengembalikan tulisan tangannya.

## Tambahan 0.1.58 ke atas

- **Ukuran huruf bisa diketik angkanya:**
  - Saat mengetik teks di halaman: ketuk angka ukuran di bilah alat melayang, keyboard berganti ke angka, ketik
    ukurannya (misalnya 18 atau 12,5) lalu Selesai/OK. Ukurannya langsung terlihat sambil diketik.
  - Saat teks atau stiker dipilih (alat Pilih): bilah aksi di atas punya kolom ukuran (pt) yang bisa diketuk dan
    diketik, plus tombol − dan + (naik-turun 1 pt).
  - Ukuran 6–120 pt. Mengubah ukuran dengan menarik pegangan pilihan tetap bisa.

## Tambahan 0.1.59 ke atas: widget layar utama

- **Widget "Catatan terbaru"** (4×3, bisa diubah ukurannya): empat catatan yang terakhir diubah beserta gambar
  halaman pertamanya; ketuk untuk langsung membuka catatannya. Tombol **+** membuat catatan baru (kertas seperti
  pilihan terakhir, di buku yang terakhir dipakai) dan langsung membukanya.
- **Widget "Satu catatan"** (2×3): saat dipasang, pilih catatannya; widget menampilkan halaman pertama dan judulnya,
  ketuk untuk membuka. Di Android 12 ke atas bisa diatur ulang (tahan widget → ubah).
- Widget ikut diperbarui saat catatan dibuat, diganti nama, dihapus, atau selesai ditulis (gambar kecilnya dibuat
  saat keluar dari catatan).
- Cara memasang di HyperOS: tahan bagian kosong layar utama → Widget → cari "Hana Note".

## Tambahan 0.1.60 ke atas: mode Teks ala Word, checklist, widget bergulir

- **Mode Pensil dan mode Teks:** saklar *Pensil | Teks* di kiri baris alat (tablet), atau tombol keyboard di baki
  alat (ponsel dan layar penuh).
  - **Teks:** pena dan jari tidak menulis. Ketuk di mana saja di halaman lalu langsung ketik, seperti di Word:
    baris mengalir sampai tepi kanan halaman, Enter membuat paragraf baru. Ketuk tepat di bawah teks yang sudah
    ada untuk melanjutkannya (baris kosong ditambahkan sampai ke tempat yang diketuk; bila tidak jadi diisi,
    dibuang lagi). Ketuk teks untuk menaruh kursor di huruf itu, ketuk stiker untuk mengetik isinya. Geser
    dengan jari atau pena untuk menggulir, dua jari untuk memperbesar.
  - Pita format di atas (tablet): huruf, ukuran (bisa diketik), **B** tebal, *I* miring, U garis bawah,
    S coret, warna, perataan, daftar berpoin/bernomor/centang (hanya untuk paragraf di kursor), salin, potong,
    tempel, pilih semua, Selesai. Belum mengetik? Pita mengatur gaya untuk teks berikutnya.
  - Tebal/miring/garis bawah/coret berlaku per huruf: pilih kata lalu tekan tombolnya, atau tekan tombolnya
    dulu lalu ketik. Tersimpan bersama catatan (format berkas versi 12).
  - **Pensil:** kembali menulis dengan alat terakhir.
- **Checklist dicentang manual:** ketuk kotaknya untuk mencentang, dan kalimatnya langsung tercoret. Bisa dengan
  jari atau pena, di mode Pensil, Teks, maupun Pilih, juga saat teks itu sedang diketik dan di dalam stiker.
  Bidang ketuknya lebih lebar, dan ketukan pena yang cepat tidak lagi jadi titik. Bisa diurungkan.
- **Widget lebih jelas dan bisa digulir:**
  - *Catatan terbaru:* daftar sampai 40 catatan yang bisa digulir, dengan judul besar, waktu ubah, dan cuplikan
    isinya (teks ketik dan tulisan tangan yang sudah terbaca).
  - *Satu catatan:* isi catatan bisa digulir ke atas dan bawah. Di atas ada *Daftar centang* (semua butir
    centang di catatan itu): ketuk butirnya untuk mencentang langsung dari layar utama, tanpa membuka aplikasi,
    dan kalimatnya tercoret. Di bawahnya halaman-halaman catatan selebar widget (bagian kosong dipangkas),
    ketuk untuk membuka catatan tepat di halaman itu. Perbesar widgetnya supaya tulisan makin besar.

## Tambahan 0.1.61 ke atas

- **Mode Teks tanpa kotak:** saat mengetik di mode Teks, tidak ada lagi kotak/bingkai di sekeliling teks; hanya
  kursor dan huruf, seperti mengetik di Word.
- **Mode Pensil: teks bisa dipilih dan dipindah.** Ketuk teks sekali (jari atau pena): teks terpilih dan bisa
  digeser, diubah ukurannya, atau dihapus lewat bilah pilihan. **Ketuk dua kali** untuk langsung mengetik di
  teks itu (kursor di huruf yang diketuk). Sentuh tempat lain untuk melepas pilihan; pena langsung menulis lagi.
  Di mode Teks, ketuk teks tetap langsung mengetik.

## Tambahan 0.1.62 ke atas

- **Rekam suara dan Dikte tidak langsung mulai:** mengetuk ikonnya hanya membuka jendelanya. Pilih bahasa dulu
  (untuk dikte) dan bersiap, lalu ketuk tombol bulat besar atau **Mulai rekam / Mulai dikte**. Batal menutup
  jendela tanpa merekam apa pun. Setelah mulai, Jeda/Lanjut dan Selesai/Sisipkan tetap seperti sebelumnya.

## Tambahan 0.1.63 ke atas: Sampah

- **Sampah:** menghapus catatan atau buku tidak lagi langsung hilang; isinya dipindah ke Sampah (ikon tempat
  sampah di bilah atas rak, dengan angka jumlah isinya).
- Di Sampah: **Pulihkan** mengembalikan catatan ke bukunya (bila bukunya sudah tidak ada, ke buku pertama di
  rak); memulihkan buku mengembalikan buku beserta semua catatan yang ikut terhapus bersamanya. Ikon merah
  **Hapus permanen** dan tombol **Kosongkan sampah** menghapus selamanya (dengan konfirmasi).
- Isi Sampah yang sudah lebih dari 30 hari terhapus permanen dengan sendirinya (diperiksa saat aplikasi dibuka).
- Isi Sampah tidak ikut dicadangkan dan tidak muncul di pencarian atau widget. Memulihkan cadangan yang berisi
  catatan yang sedang di Sampah mengembalikannya ke rak.

## Tambahan 0.1.64 ke atas: teks duduk di garis kertas

- **Kertas bergaris:** teks ketik baru (mode Teks, atau tombol Teks) langsung duduk tepat di atas garis kertas:
  baris pertamanya di garis terdekat di bawah titik yang diketuk, dan jarak antarbarisnya sama dengan jarak garis
  (tiap Enter turun tepat satu garis; huruf besar memakai dua garis). Garis dasarnya tidak bergeser walau
  teksnya panjang.
- Mulai mengetik dari kiri halaman kini dimulai di kanan garis margin merah, bukan menimpanya.
- Kursor hanya setinggi huruf dan berhenti di garis, tidak menembus ke bawah garis.
- Mengubah ukuran atau jenis huruf teks bergaris tetap menjaga baris pertamanya di garis yang sama; menggeser teks
  bergaris (tanpa mengubah ukurannya) membuatnya kembali duduk di garis terdekat.
- Format berkas versi 13 (menyimpan jarak baris teks).

## Tambahan 0.1.65 ke atas: nama baru WInote

- Aplikasi berganti nama menjadi **WInote**, dengan logo baru: huruf W tulisan tangan dan pensil sebagai huruf I,
  di atas garis kertas. Di Android 13 ke atas, logo ikut warna tema bila ikon bertema dinyalakan.
- Ini pembaruan biasa: pasang menimpa versi lama, semua catatan, buku, dan pengaturan tetap ada (identitas
  aplikasi di sistem tidak berubah).
- Berkas cadangan baru bernama "WInote-cadangan-….zip". Cadangan lama "HanaNote-cadangan-….zip" tetap bisa
  dipulihkan dan ikut dirapikan saat cadangan lama dihapus otomatis.
- Warna aksen "Hana" berganti nama jadi "Anggur" (warnanya sama).
- File APK sekarang bernama WInote-0.1.N.apk.

## Tambahan 0.1.66 ke atas: Mode Baca

- **Mode baca:** ikon buku terbuka di bilah atas penyunting. Catatan terkunci, hanya untuk dibaca:
  - pena dan jari hanya menggulir; dua jari memperbesar; sapu ke samping membalik halaman;
  - rekaman suara tetap bisa diputar dan link tetap bisa dibuka;
  - tidak bisa menulis, menghapus, memilih, mengetik, mencentang, mengurungkan, mengganti nama, atau
    menambah/memindah/menghapus halaman. Bilah alat dan fitur disembunyikan supaya halaman lebih luas.
- Tanda "Mode baca" tampil di atas halaman, dengan tombol **Sunting** untuk kembali menyunting. Di mode baca,
  tombol Layar penuh memberi tampilan baca penuh layar; tombol bagikan/ekspor tetap ada.
- Mode baca diingat per catatan: catatan yang ditutup dalam mode baca dibuka lagi dalam mode baca.

## Tambahan 0.1.69 ke atas: mengetik di dalam tabel

- **Ketuk dua kali tabel** (jari atau pena, di mode Pensil; atau ketuk dua kali tabel yang sedang dipilih di
  mode Pilih) untuk langsung mengetik di sel yang diketuk; keyboard muncul. Di mode Teks cukup ketuk sekali.
  Dengan pena, titik dari ketukan pertama dibuang otomatis.
- Teks sel menjadi bagian dari tabel: mengalir mengikuti lebar kolom, di tengah tinggi baris, dan baris yang
  teksnya tidak muat otomatis dipertinggi (seperti tabel di Word). Baris judul ditebalkan.
- Tabel digeser, diperbesar, atau diubah susunannya: teksnya ikut dan tetap di selnya (mengalir ulang bila
  lebarnya berubah). Menambah/mengurangi baris atau kolom tidak mengacak isi sel.
- Saat mengetik di sel: ketuk sel lain di tabel yang sama untuk langsung pindah; tombol ‹ › untuk sel
  sebelumnya/berikutnya (setelah sel terakhir, baris baru ditambahkan); tombol "+ Baris" menambah baris di
  bawahnya. Huruf, ukuran, dan perataan berlaku untuk seluruh tabel. Tab di keyboard fisik pindah ke sel berikutnya.
- Isi tabel ikut dicari dan tampil di cuplikan widget. Format berkas versi 14.

## Tambahan 0.1.71 ke atas: garis dalam tabel bisa digeser

- Pilih tabel (alat Pilih), lalu **geser garis di dalamnya**: garis kolom mengubah lebar dua kolom di kiri-kanannya,
  garis baris mengubah tinggi dua baris di atas-bawahnya. Ukuran luar tabel tetap.
- Tanda pil kecil di atas tiap garis kolom dan di kiri tiap garis baris menunjukkan garis yang bisa digeser (dan
  bisa dipegang juga); garis yang sedang digeser disorot.
- Teks di sel ikut mengalir ulang; baris yang teksnya jadi tidak muat otomatis dipertinggi, dan baris tidak bisa
  dibuat lebih pendek dari teksnya.
- Saat sedang mengetik di sel, garis dalam tabel itu juga bisa langsung digeser.
- Bisa diurungkan.

## Tambahan 0.1.72 ke atas: Ruang Gambar

- **Tombol + di beranda** (rak dan isi buku) sekarang punya pilihan **Gambar baru**, selain Buku/Catatan baru.
  Ini membuka ruang gambar khusus (mesin dari aplikasi Goresan): kanvas OpenGL berlapis, layar penuh, gelap
  seperti Procreate. Pilih ukuran kanvas, lalu mulai menggambar.
- Gambar terbaru tampil di deretan **Gambar** di atas rak; ketuk untuk melanjutkan, **Lihat semua** untuk galeri
  (ganti nama, hapus, kanvas baru). Selesai menggambar (tombol Galeri/kembali) langsung kembali ke beranda.
- Fitur di ruang gambar:
  - **Masukan jari atau pena:** tombol "Pena saja / Jari + pena" di bilah atas (juga di Aksi).
  - **Layer:** tambah, duplikat, gabung, urutan, opasitas, 26 mode campur, **Alpha Lock**, Clipping Mask, kunci.
  - **ColorDrop:** seret lingkaran warna (kanan atas) ke objek untuk mewarnai area itu; atur ambangnya.
  - **Kuas:** 22 kuas bawaan + Studio Kuas; **Impor kuas** (di panel kuas): berkas **.brush/.brushset**
    Procreate (bentuk ujung dan tekstur, nama, jarak, sebaran) atau **gambar PNG/JPG** sebagai cap kuas.
    Kuas impor masuk kategori sendiri dan bisa diubah/dihapus.
  - **Ekspor:** PNG (biasa/transparan) dan JPG ke Galeri › Pictures/WInote, **PDF** dan PSD berlapis ke
    Download/WInote, bagikan ke aplikasi lain.
  - Urungkan/ulangi, transformasi, penyesuaian warna, blur, pipet, sisipkan foto.
- Butuh Android 10 ke atas. Gambar disimpan terpisah dari catatan dan belum ikut cadangan WInote.

## Perbaikan 0.1.78: Ruang Gambar

- **Ganti kuas tidak lagi membuat kanvas macet.** Membuka pustaka kuas membuat pratinjau goresan tiap kuas, dan
  salah satu hitungannya menghasilkan NaN sehingga mesin gambar berputar tanpa akhir sampai memori habis; setelah
  itu goresan apa pun tidak tampil. Hitungan diperbaiki dan pemroses goresan kini kebal terhadap nilai tidak wajar
  (serta dibatasi jumlah cap per goresan).
- **ColorDrop tidak lagi mengunci alat.** Seret lingkaran warna ke dalam bentuk tertutup: area langsung terisi dan
  bilah ambang muncul. Isian tersimpan otomatis begitu mulai menggores lagi, ganti kuas, membuka panel, menjatuhkan
  warna lagi, atau menutup gambar; "Batal"/tombol kembali membatalkannya.

## Tambahan 0.1.79: Bentuk otomatis di Ruang Gambar

- **Tahan pena di ujung goresan** (sekitar setengah detik) dan coretan tangan langsung dirapikan menjadi bentuk:
  garis lurus, lingkaran, elips, kotak/persegi panjang (juga yang miring), segitiga, segi banyak, garis patah
  (V/L), atau busur. Coretan yang bukan bentuk (tulisan, arsiran, spiral) dibiarkan apa adanya.
- Selama pena masih ditahan, geser pena untuk **mengubah ukuran dan memutar** bentuknya (garis lurus: ujungnya
  ikut pena).
- Ketebalan dan warna mengikuti kuas dan tekanan pena saat menggambar.
- **Urungkan sekali** mengembalikan coretan tangan aslinya; urungkan lagi menghapusnya.
- Bisa dimatikan di Aksi › Preferensi › **Bentuk otomatis**.
- Stabilisasi garis sudah ada per kuas: ketuk kuas yang dipilih › Studio Kuas › Goresan › **StreamLine** dan
  **Stabilisasi**.

## Perbaikan 0.1.80: ColorDrop dan penghapus

- **ColorDrop tanpa pita pucat:** isian kini menembus sisi lembut garis (bagian tepi yang setengah transparan),
  jadi tidak ada garis putih tipis di antara garis dan isian.
- **Garis dan isian sewarna menyatu:** bila warna garis sama dengan warna isian, isian juga mengisi di belakang
  badan garis. Garis dari kuas yang tidak 100% pekat (aliran/flow di bawah 100%) jadi tampak sama persis dengan
  isiannya; tepi luar garis tetap halus. Garis yang warnanya beda (mis. hitam) tetap seperti aslinya.
- **Penghapus tidak berhenti di tengah jalan:**
  - Bentuk otomatis hanya berlaku untuk kuas, tidak untuk penghapus/baur (berhenti sejenak saat menghapus aman).
  - Telapak tangan yang menyentuh layar dalam 1,5 detik setelah pena menyentuh/melayang diabaikan: tidak memicu
    pipet, tidak dianggap ketukan dua/tiga jari (urungkan/ulangi).
  - Bila telapak tangan sempat memicu pipet, pena yang menyentuh langsung membatalkannya dan menggambar.
  - Bila sistem merebut sentuhan di tengah goresan pena (mis. gestur tiga jari HyperOS), goresan yang sudah
    dibuat disimpan, bukan dibuang.

## Tambahan 0.1.81: Grup layer, dan goresan tidak putus

- **Goresan pena tidak putus lagi di tengah jalan.** Penyebabnya simpan otomatis (4 detik setelah goresan
  sebelumnya) yang menutup paksa goresan yang sedang berjalan. Sekarang simpan otomatis menunggu sampai pena
  diangkat. Bentuk otomatis juga dibuat lebih ketat: pena harus benar-benar diam 0,7 detik.
- **Grup layer** (seperti folder di Procreate):
  - Panel Layer › **Pilih** › ketuk beberapa layer › **Kelompokkan**. Atau ketuk layer aktif › *Buat grup dari
    layer ini*.
  - Kepala grup: lipat/buka (panah), sembunyikan/tampilkan seluruh isi grup (mata), dan menu: ganti nama,
    pisahkan (bubarkan), **ratakan jadi satu layer**, duplikat, naikkan/turunkan grup, hapus grup & isinya.
  - Naikkan/Turunkan layer memperhatikan grup: di ujung grup layer keluar dari grup; layer lepas yang bertemu grup
    terbuka masuk ke grup itu, grup terlipat dilompati. Menu layer juga punya *Keluarkan dari grup*.
  - Layer baru ikut masuk grup layer yang sedang aktif.
  - Semua perubahan grup bisa diurungkan, tersimpan di karya, dan ikut ke **PSD sebagai folder grup** Photoshop.

## Tambahan 0.1.82: Tahan & seret layer

- Di panel Layer, **tahan sebuah layer (atau kepala grup) sebentar** sampai bergetar, lalu seret:
  - **Di celah antar-layer**: layer dipindah ke situ. Garis biru menunjukkan tempatnya; garis menjorok berarti
    layer akan masuk ke grup. Di celah tepat di bawah anggota terakhir grup, lepas di **sisi kanan** untuk masuk ke
    grup atau **sisi kiri** untuk tetap di luar (di bawah grup).
  - **Di atas layer lain** (bingkai biru): kedua layer langsung jadi grup baru. Bila layer itu sudah di dalam grup,
    layer yang diseret ikut masuk ke grup tersebut.
  - **Di atas kepala grup**: masuk ke grup itu (paling atas).
  - **Seret kepala grup** untuk memindah seluruh grup (grup tidak bisa dimasukkan ke grup lain).
- Daftar bergulir sendiri bila diseret ke tepi atas/bawah. Semua pemindahan bisa diurungkan.

## Tambahan 0.1.83: Mode campur ala Procreate, gambar di dalam buku

- **Pengaturan layer seperti Procreate:** ketuk huruf mode (mis. "N") di baris layer. Muncul opasitas dengan
  persen, lalu daftar semua mode campur berkelompok (Multiply…Darker Color · Normal · Lighten…Lighter Color ·
  Overlay…Hard Mix · Difference…Divide · Hue…Luminosity) lengkap dengan ikon; yang terpilih disorot biru dan
  langsung diterapkan (bisa diurungkan).
- **Gambar ada di dalam buku**, bukan lagi di deretan "Gambar" di atas rak:
  - Di dalam buku, tombol + › **Gambar baru**. Gambarnya tampil di antara catatan (keterangan "Gambar") dan dibuka
    di ruang gambar saat diketuk.
  - Bisa disematkan, diganti nama (nama karya ikut berubah), dipindah ke buku lain, diurutkan, dan dihapus ke
    Sampah seperti catatan; hapus permanen ikut menghapus berkas gambarnya.
  - Gambar lama yang belum punya buku dipindah otomatis ke buku **"Gambar"**.
  - Gambar kini ikut **cadangan WInote** (dan dipulihkan bersamanya).

## Tambahan 0.1.84: Pindah beberapa layer atau satu grup bersama

- **Di kanvas:** alat Transformasi (panah) kini menggeser, memutar, mengubah ukuran, dan membalik **semua layer yang
  dipilih** sekaligus. Caranya: panel Layer › **Pilih** › ketuk layer-layer (ketuk kepala grup = pilih seluruh isinya)
  › **Pindah bersama** (atau ketuk ikon panah). Untuk satu grup: ketuk kepala grup › **Pindah & ubah ukuran grup**.
  Hasilnya satu langkah urungkan untuk semua layer. Pratinjau diambil langsung dari tiap layer, jadi tidak butuh
  memori tambahan walau layernya banyak.
- **Di panel:** saat mode Pilih, tahan & seret salah satu layer terpilih untuk memindah **semua yang dipilih**
  bersama (urutannya tetap) ke celah lain, ke dalam grup, atau lepas di atas layer lepas untuk menjadikannya grup
  baru. Grup yang seluruh isinya ikut dipilih tetap utuh.

## Tambahan 0.1.85: Semua penyesuaian ala Procreate

Menu **Penyesuaian** (ikon tongkat ajaib) kini berisi seluruh daftar Procreate, dikelompokkan Warna · Blur · Efek ·
Alat. Semuanya bekerja pada layer aktif dengan pratinjau langsung, **Terapkan/Batal**, dan satu langkah urungkan.

- **Warna:** Rona/Saturasi/Kecerahan, **Keseimbangan Warna** (Bayangan, Nada tengah, Sorotan: Sian↔Merah,
  Magenta↔Hijau, Kuning↔Biru), **Kurva** (Gamma, Merah, Hijau, Biru; ketuk untuk menambah titik, seret untuk
  mengubah), **Peta Gradien** (8 preset + "Warna kuas", jumlah 0–100%).
- **Blur:** Gaussian, **Blur Gerak** (jumlah + arah), **Blur Perspektif** (Posisional/Searah; ketuk kanvas untuk
  memindah titik pusat).
- **Efek:** **Noise** (Awan, Gelombang, Punggung; skala, oktaf, turbulensi, acak lagi), **Pertajam**, **Bloom**
  (jumlah, transisi, ukuran, bakar), **Glitch** (Artefak, Gelombang, Sinyal, Pecah), **Halftone** (Warna penuh,
  Sablon, Koran), **Aberasi Kromatik** (Perspektif dari titik pusat, atau Geser satu arah).
- **Liquify:** Dorong, Putar kanan, Putar kiri, Cubit, Kembangkan, Kristal, Tepi, Pulihkan; atur Ukuran, Tekanan,
  Distorsi, dan **Sesuaikan** (mengecilkan seluruh efek), plus **Atur ulang**. Tekanan pena ikut dihitung; mode
  putar/cubit/kembangkan terus bekerja selama pena ditahan. Dua jari tetap untuk geser/perbesar kanvas.
- **Klon:** geser lingkaran sumber dengan jari (atau **Atur sumber** lalu ketuk kanvas), lalu gambar dengan kuas
  apa pun untuk menyalin dari sumber. Sumber ikut bergerak bersama pena dengan jarak tetap, seperti di Procreate.
- Saat penyesuaian terbuka, jari tetap bisa menggeser/memperbesar kanvas untuk melihat hasilnya.

## Tambahan 0.1.86: Nomor layer baru urut

- Layer baru kini diberi nama **Layer N** dengan N = jumlah layer + 1 (sama dengan hitungan di panel Layer), jadi
  menambah layer berturut-turut menghasilkan Layer 2, Layer 3, Layer 4, dst. Bila nama itu sudah dipakai, nomornya
  dinaikkan supaya tidak kembar. Grup baru memakai aturan yang sama (Grup 1, Grup 2, …).
- Nama layer lama di karya yang sudah ada tidak diubah.

## Tambahan 0.1.87: Bentuk otomatis untuk penghapus

- Tahan pena di ujung goresan **penghapus** kini juga merapikan hapusan jadi garis, lingkaran, elips, kotak,
  segitiga, atau busur (sama seperti kuas). Sekali urungkan mengembalikan hapusan tangan aslinya.
- Bisa dimatikan sendiri di Pengaturan › **Bentuk otomatis untuk penghapus**, bila penghapusan terasa berhenti saat
  pena diam sebentar. Alat baur tetap tidak pernah diubah jadi bentuk.

## Tambahan 0.1.88: Bentuk presisi & transformasi ala Procreate

**Bentuk presisi (QuickShape + satu jari).** Setelah bentuk otomatis muncul dan pena masih ditahan, sentuhkan satu
jari di layar: bentuknya jadi presisi.
- Elips → **lingkaran sempurna**, kotak → **persegi**, segitiga → **segitiga sama sisi**, segi banyak → segi-n
  beraturan.
- Garis lurus dan garis patah → sudut kelipatan 15°; busur → sapuan kelipatan 45° (setengah lingkaran, seperempat, …).
- Selama jari ditahan, memutar bentuk dengan pena ikut dibulatkan per 15°. Berlaku juga untuk penghapus.

**Transformasi** (ikon panah) kini seperti Procreate, dengan bilah di bawah:
- **Bebas**: seret sudut/tepi untuk mengubah ukuran tanpa menjaga proporsi.
- **Seragam**: seret sudut/tepi, proporsi tetap.
- **Distorsi**: seret sudut untuk perspektif, seret tepi untuk memiringkan.
- **Warp**: kisi 4×4; seret titik atau bagian dalam kotak untuk melengkungkan (satu layer).
- Bulatan hijau di atas kotak untuk **memutar**; dua jari tetap untuk geser/perbesar/putar.
- **Snapping**: kotak menempel ke tengah dan tepi kanvas (garis bantu oranye), putaran per 15°.
- **Balik H**, **Balik V**, **Putar 45°**, **Pas kanvas**, **Atur ulang**.
- **Interpolasi**: Terdekat (piksel tajam) / Bilinear / Bikubik — ketuk untuk berganti; tersimpan.

## Tambahan 0.1.89: Bentuk presisi tanpa jari kedua

- Di Android, sentuhan jari biasanya ditahan sistem selama pena menempel layar (penolakan telapak tangan), jadi jari
  kedua sering tidak sampai ke aplikasi. Sekarang bentuk presisi bisa didapat dengan:
  - **Tahan lebih lama**: sesudah bentuk rapi muncul, tetap tahan pena diam sekitar 1 detik lagi → lingkaran
    sempurna, persegi, segitiga sama sisi, segi-n beraturan, garis per 15°. Lepas lebih cepat bila ingin bentuk
    biasa (elips, kotak panjang). Bisa dimatikan di Pengaturan › **Tahan lebih lama = bentuk presisi**.
  - **Tombol di pena** ditekan saat bentuk ditahan.
  - **Jari kedua** tetap berfungsi bila perangkat mengirim sentuhannya (termasuk sebagai aliran sentuhan terpisah
    di Android 15). Bila sistem membatalkan goresan pena karena jari menyentuh saat bentuk ditahan, bentuknya juga
    dijadikan presisi.
- Sentuhan telapak tangan yang datang sebagai aliran terpisah tidak lagi mengganggu goresan pena yang sedang berjalan.

## Tambahan 0.1.90: Pilihan (Selection) ala Procreate

Ikon **Pilihan** (kotak bergaris putus-putus) di bilah atas, di antara Penyesuaian dan Transformasi.
- **Cara memilih:** **Otomatis** (ketuk area berwarna mirip di layer aktif; tahan lalu geser kiri/kanan untuk
  mengubah ambang), **Bebas** (seret untuk melingkari, atau ketuk titik-titik sudut lalu ketuk titik pertama untuk
  menutup), **Persegi**, **Elips** (seret).
- **Tambah / Kurangi**: pilihan baru ditambahkan ke atau dikurangkan dari pilihan yang ada.
- **Balik** (yang tidak terpilih jadi terpilih), **Salin & Tempel** (isi pilihan disalin ke layer baru),
  **Perhalus** (tepi lembut 0–100 px), **Simpan & Muat** (simpan pilihan untuk dipakai lagi selama karya terbuka),
  **Isi warna** (isi pilihan dengan warna aktif), **Hapus** (buang pilihan).
- Bagian di luar pilihan diberi arsir miring; tepinya garis putus-putus.
- Selama ada pilihan: **kuas, penghapus, baur, ColorDrop, Klon, dan semua Penyesuaian** hanya mengubah bagian di
  dalam pilihan; **Transformasi** hanya memindah isi pilihan (bagian lain tetap di tempat) dan pilihannya ikut pindah.

## Tambahan 0.1.91: ColorDrop tanpa garis putih tipis

- Di kanvas besar (sisi ≥ 2400 px), isian ColorDrop di dalam garis yang miring/melengkung (mis. lingkaran di arah
  serong) menyisakan garis putih tipis 1 piksel di tepi dalam garis, dan menggeser ambang tidak menolong. Penyebabnya:
  celah garis ditutup dengan penebalan berbentuk kotak, tetapi isian dikembalikan hanya ke 4 arah. Sekarang
  pengembaliannya juga ke arah serong (tanpa menembus garis serong yang tipis), jadi isian menempel rapat ke garis.

## Tambahan 0.1.92: Tidak tertutup sendiri saat memori penuh

- Laporan galat 0.1.90: aplikasi tertutup sendiri di utas `goresan-isi` (ColorDrop/pilihan) karena memori Java
  (512 MB) habis di kanvas besar (3200 × 2136 = 6,8 juta piksel; satu salinan layer ±27 MB).
- Riwayat urungkan kini paling banyak 25% memori (dulu 35%), dan selalu disisakan memori cadangan untuk kerja berat:
  bila kurang, langkah urungkan **terlama** dibuang dulu (diberi tahu lewat pesan), langkah terbaru tetap.
- Menggeser ambang ColorDrop dengan cepat tidak lagi menghitung ulang setiap nilai yang sudah lewat.
- Bila memori tetap habis di thread bantu, aplikasi tidak tertutup: langkah itu dibatalkan, riwayat lama
  dikosongkan, dan muncul pesan untuk mencoba lagi (ColorDrop mencoba ulang sekali secara otomatis).
- Pemakaian memori dikurangi: pemadatan/pembongkaran riwayat sepotong-sepotong (tanpa salinan penuh), ColorDrop
  melepas data sementara lebih awal, dan Perhalus tepi pilihan memakai 1 byte per piksel (dulu 4).

## Tambahan 0.1.93: Kanvas khusus & pengaturan latar

- **Kanvas baru** kini membuka layar **Kanvas khusus** seperti Procreate:
  - **Ukuran**: Lebar, Tinggi, DPI, dan perkiraan **Maksimal layer**; diisi lewat papan angka sendiri dengan satuan
    **Milimeter / Sentimeter / Inci / Piksel**, tombol Hapus, Berikutnya, Selesai. Mengubah DPI saat satuannya fisik
    (mm/cm/inci) menjaga ukuran cetak dan menyesuaikan jumlah piksel.
  - **Ukuran siap pakai**: layar Xiaomi Pad 7, persegi, A3/A4/A5 (300 DPI), 4K, Instagram 4:5.
  - **Properti kanvas**: warna latar (pemilih warna + contoh warna) dan **Latar disembunyikan** (transparan), dengan pratinjau.
- **Pengaturan latar** di panel Layer: ketuk baris **Warna latar** untuk memilih warna latar (langsung terlihat),
  memakai warna aktif, atau menyembunyikan latar. Selesai = satu langkah urungkan, Batal = kembali seperti semula.
- **DPI** disimpan bersama karya, bisa diubah di **Aksi › Ubah DPI** (piksel tetap), dan ikut ditulis ke file
  PNG/JPG (pHYs/JFIF), PSD (ResolutionInfo), serta menentukan ukuran halaman PDF.

## Tambahan 0.1.94: Kanvas khusus di tablet tegak

- Di tablet tegak (mis. Xiaomi Pad 7 diputar), tombol paling kanan papan angka (Hapus, Berikutnya, Selesai) terpotong.
  Sekarang menu Ukuran / Ukuran siap pakai / Properti kanvas pindah ke atas bila layar sempit, papan angka
  mengikuti lebar layar, dan pratinjau latar turun ke bawah bila tidak muat. Tampilan mendatar tetap seperti dulu.

## Tambahan 0.1.95: Impor kuas Photoshop (.abr)

- **Impor kuas** kini menerima berkas **.abr** Photoshop (versi 1, 2, 6, 7, 10): semua kuas bergambar (sampled)
  dalam satu berkas masuk ke kategori baru dengan nama preset aslinya (mis. "Underline 1" … "Underline 20").
  Diameter, jarak cap, sudut, dan kebulatan dari preset ikut terbaca. Kuas bulat bawaan Photoshop (computed) dilewati.
- Kuas yang gambarnya sangat lebar/besar (garis bawah, ornamen, tanda tangan) dijadikan **stempel**: sekali ketuk =
  satu cap utuh, ukuran tidak mengikuti tekanan; besarnya diatur dengan penggeser ukuran.
- Ujung kuas impor yang besar disimpan sampai 1024 × 1024 supaya cap besar tetap tajam.

## Tambahan 0.1.96: Kuas stempel mengikuti tarikan

- Kuas stempel (mis. Underline dari .abr) dulu tercap kecil berulang-ulang sepanjang goresan. Sekarang
  **satu tarikan = satu cap utuh** yang membentang dari titik awal ke titik akhir tarikan dan ikut arahnya
  (ditarik dari kanan ke kiri pun tetap tegak; hampir mendatar dibuat mendatar). **Ketuk** = satu cap seukuran kuas.
- Studio Kuas punya sakelar **Stempel** untuk menyalakan/mematikan mode ini di kuas mana pun. Kuas stempel yang sudah
  diimpor di 0.1.95 otomatis dikenali, tidak perlu impor ulang.

## Tambahan 0.1.97: Hapus daftar kuas

- Daftar kuas buatan sendiri/impor (mis. "20 Underline Brushes", "arabic 123", "Kuasku") kini bisa **dihapus
  sekaligus** beserta isinya, atau **diganti nama**: pilih daftarnya lalu ketuk **Hapus daftar** / **Ganti nama** di
  atas daftar kuas, atau tekan lama nama daftarnya. Ada konfirmasi sebelum menghapus. Daftar bawaan tidak bisa dihapus.
- **Tekan lama** sebuah kuas: Pengaturan kuas, Duplikat, Hapus kuas (kuas buatan sendiri), atau Kembalikan bawaan.
- Bila kuas yang sedang dipakai (kuas, baur, atau penghapus) ikut terhapus, alat itu kembali ke kuas bawaannya.
  Berkas gambar ujung/tekstur kuas impor ikut dibersihkan.

## Tambahan 0.1.98: Tanpa bulatan saat pena didekatkan

- Bulatan yang muncul saat ujung pena didekatkan ke kanvas kini **tidak tampil**: lingkaran kuas milik aplikasi mati
  bawaan (bisa dinyalakan lagi di **Aksi › Lingkaran kuas saat pena melayang**), dan penunjuk pena dari sistem
  (Android/HyperOS) disembunyikan di atas kanvas.

## Tambahan 0.1.99: Impor .abr lengkap seperti Procreate, dan pola

- Kuas coretan/ornamen dari .abr (mis. kuas tinta coretan) dulu tercap berulang-ulang sepanjang goresan. Sekarang
  gambar besar yang disimpan **seukuran aslinya tanpa dinamika** dikenali sebagai **stempel**: satu tarikan = satu
  coretan utuh, ketuk = satu cap.
- Preset Photoshop dibawa ke kuas seperti Studio Kuas Procreate: **bentuk** (gambar ujung, dibalik bila flip),
  **tekstur/grain** dari pola (pattern) yang dipakai kuas (skala, kedalaman, balik), dan **dinamika**: ukuran dan
  opasitas mengikuti tekanan/kemiringan pena, variasi ukuran/sudut/opasitas, sebaran dan jumlah cap, arah ujung
  mengikuti goresan atau pena. Jarak cap, sudut, dan kebulatan tetap terbaca.
- Kuas **bulat bawaan Photoshop** (computed) kini ikut diimpor sebagai bulat keras/lembut. Ukuran awal tiap kuas =
  diameter presetnya.
- **Impor pola**: berkas **.pat** Photoshop (abu-abu, RGB, indexed, CMYK) dan GIMP jadi **kuas pola**: melukis
  memunculkan pola itu dengan warna yang dipilih.
- Studio Kuas menampilkan **Kekuatan tekstur** dan **Skala tekstur** untuk kuas bertekstur pola hasil impor.

## Tambahan 0.1.100: Panduan menggambar (Drawing Guide) seperti Procreate

- **Aksi › Kanvas › Panduan menggambar** menyalakan/mematikan garis panduan di atas kanvas; **Edit panduan
  menggambar** membuka layar edit seperti Procreate: pita warna garis (plus putih/hitam), jenis panduan, Opasitas,
  Ketebalan, Ukuran grid, dan sakelar **Bantuan menggambar**. Atur ulang / Batal / Selesai di atas.
- Jenis panduan:
  - **Grid 2D** dan **Isometrik**: seret titik hijau untuk memindah, titik biru untuk memutar (menempel per 15°).
  - **Perspektif**: ketuk kanvas untuk membuat 1, 2, atau 3 titik hilang; seret untuk memindah; ketuk titik lalu
    **Hapus titik**. Garis horizon ikut tampil.
  - **Simetri**: Vertikal, Horizontal, Kuadran, Radial, dengan pilihan **Simetri putar** (salinan diputar, bukan
    dicerminkan). Titik hijau/biru untuk memindah/memutar sumbu.
- **Bantuan menggambar** berlaku per layer (seperti Drawing Assist): goresan dikunci ke sumbu grid, sumbu isometrik,
  atau arah ke titik hilang (plus garis tegak/mendatar); di Simetri goresan dicerminkan/diputar. Bisa juga dinyalakan
  dari menu layer (**Bantuan menggambar**); layer yang memakainya diberi label "Bantuan". Memilih Simetri otomatis
  menyalakan bantuan di layer aktif.
- Kuas, penghapus, kuas stempel, bentuk otomatis, dan prediksi goresan ikut tercermin. Alat baur tidak dicerminkan.
- Panduan disimpan bersama karya. Garis panduan hanya tampil di layar, tidak ikut ekspor.

## Tambahan 0.1.101: Kuas cat air natural dan kertas kanvas

- Kategori kuas baru **Cat Air**: Cat Air Utama, Cat Air Basah, Detail Cat Air, Lapisan Tipis, Kuas Kering, Percikan
  Cat Air. Sapuan cat air diolah seperti cat sungguhan: **tepi basah yang tak rata** dan sedikit **lebih gelap saat
  mengering**, **bercak** di dalam sapuan, pigmen **mengendap di lekukan kertas** (granulasi), dan **lapisan menumpuk**
  (sapuan di atas cat jadi lebih pekat). Penghapus dengan kuas cat air mengangkat cat dengan tepi lembut.
- Studio Kuas punya bagian **Cat air** (Efek cat air, Kepekatan pigmen, Tepi gelap, Tepi lembut, Bercak, Granulasi,
  Lapisan menumpuk) untuk kuas mana pun, termasuk kuas impor.
- **Kertas kanvas** (Aksi › Kertas kanvas, tombol Tekstur kertas di panel Latar, atau saat membuat kanvas baru):
  Cat air, Cat air kasar, Cat air halus, Kertas sketsa, Kanvas, Kertas serat, Bergaris, Kotak-kotak, Titik-titik, atau
  **gambar sendiri** (foto kertas PNG/JPG dibuat bersambung otomatis, atau pola .pat). Kekuatan dan skala bisa diatur.
  Tekstur kertas tampak di cat dan latar, ikut ekspor PNG/JPG/PDF (selama latar tidak disembunyikan).

## Tambahan 0.1.102: Teks di ruang gambar

- **Aksi › Tambah teks** membuka layar Teks: ketik teks (Enter = baris baru), lalu atur di tab:
  - **Font**: 26 font bawaan dalam kategori **Komik** (Bangers, Luckiest Guy, Comic Neue, Permanent Marker, Chewy,
    Titan One, Bubblegum Sans, Patrick Hand), **Artistik** (Pacifico, Lobster, Dancing Script, Caveat, Amatic SC,
    Shadows Into Light, Fredericka the Great, Rubik Wet Paint, Monoton, Righteous), **Eksklusif** (Playfair Display,
    Cinzel, Great Vibes, Pinyon Script, Parisienne, Italiana, Marcellus, Abril Fatface), dan **Dasar** (font sistem).
    Lisensi font (OFL/Apache) ada di assets/fonts/LISENSI-FONT.txt.
  - **Gaya**: tebal, miring, garis bawah, huruf besar semua, rata kiri/tengah/kanan, ukuran huruf, skala, jarak huruf,
    jarak baris, warna.
  - **Efek**: garis tepi (tebal + warna) dan bayangan (geser, kabur, warna).
  - **Bentuk**: baris **lurus**, **lengkung** (ke atas/ke bawah), **gelombang** (tinggi dan panjang), **lingkaran**,
    atau **jalur bebas** yang digambar sendiri di kanvas; bisa dibalik sisi.
- Di kanvas: seret teks untuk memindah, seret titik biru untuk memutar dan mengubah ukuran (menempel per 90°); dua
  jari tetap menggeser/memperbesar kanvas.
- Teks jadi **layer teks** (label "Teks") yang bisa diedit lagi lewat menu layer › **Edit teks**.

## Tambahan 0.1.103: Urungkan/ulangi responsif dan stabilisasi gaya Procreate

- **Urungkan/ulangi lebih cepat dan tidak lagi "diabaikan"**:
  - Ketuk dua jari (urungkan) dan tiga jari (ulangi) tetap bekerja walau pena sedang melayang di dekat layar;
    yang menahan ketukan hanya sentuhan pena yang baru saja terjadi (telapak tangan saat menggores).
  - **Tahan dua jari** = urungkan berulang, **tahan tiga jari** = ulangi berulang, makin lama makin cepat (seperti
    Procreate). Tombol Urungkan/Ulangi di bilah samping langsung bekerja saat disentuh dan mengulang bila ditahan.
  - Langkah riwayat terbaru disimpan mentah di memori (tidak perlu dibongkar dulu), hanya bagian kanvas yang berubah
    yang digambar ulang, dan urungkan yang ditekan saat goresan masih diproses tetap dijalankan.
  - Pesan singkat menyebut langkahnya ("Urungkan goresan", "Ulangi layer", "Tidak ada yang bisa diurungkan").
- **Stabilisasi seperti Procreate** (Studio kuas › bagian **Stabilisasi**):
  - **StreamLine** — Jumlah: goresan menyusul pena dengan halus dan menyusul penuh saat pena diangkat; Tekanan:
    perubahan tekanan dihaluskan.
  - **Stabilisasi** — Jumlah: makin cepat menggores makin halus hasilnya; gerak pelan tetap teliti.
  - **Penyaring gerak** — Jumlah: getaran tangan dibuang, garis lurus dan mulus berapa pun kecepatannya;
    **Ekspresi** mengembalikan sebagian karakter tangan.
  - Pengaturan global di **Aksi › Tekanan & penghalusan** (Jumlah stabilisasi, Penyaring gerak, Ekspresi) berlaku
    untuk semua kuas, ditambahkan pada pengaturan masing-masing kuas.
  - StreamLine kuas Procreate (.brush/.brushset) ikut terbaca saat diimpor.

## Tambahan 0.1.104: Goresan tanpa jeda

- **Tinta selalu muncul tepat di ujung pena.** Penghalus garis (StreamLine, Stabilisasi, Penyaring gerak) tetap
  menghaluskan goresan akhir, tetapi selama menggambar ada "ekor" sementara yang menyambung dari ujung jalur halus,
  menyusuri gerak pena, sampai tepat di bawah ujung pena. Garis tidak lagi tertinggal beberapa senti di belakang pena.
- **Pena diam tetapi masih menempel**: goresan yang dihaluskan langsung menyusul ke ujung pena dengan sendirinya
  (sebelumnya menunggu pena bergerak lagi atau diangkat).
- Prediksi goresan (Aksi › Prediksi goresan) kini juga bekerja untuk kuas yang memakai StreamLine/Stabilisasi.

## Tambahan 0.1.105: Ujung goresan mulus

- Ekor sementara di ujung pena kini memakai penghalus yang sama dengan goresannya: goresan seolah-olah menyusul ke
  ujung pena saat itu juga. Hasilnya selalu mulus, tersambung tanpa patahan, tanpa getar/kait/zig-zag di dekat ujung
  pena, dan tepat sama dengan garis yang tergambar bila pena diangkat saat itu.
- Kuas dengan getaran acak (scatter/jitter) tidak lagi "berkedip" di ujung pena.

## Tambahan 0.1.106: Ujung akhir goresan rapi

- Saat pena diangkat, gerakan ketika ujung pena sedang terangkat (tekanannya anjlok) tidak lagi ikut digambar, dan
  ujung goresan memakai tekanan yang sebenarnya. Sebelumnya tekanan sebelumnya dipakai, sehingga ujung akhir sering
  punya "kaki" tebal yang membelok (seperti huruf L).
- Kait kecil mendadak di ujung (posisi pena bergeser ke arah kemiringan saat terangkat) dibuang.
- **Runcing di akhir** (Studio kuas › Goresan, di bawah Runcing di awal): ujung terakhir goresan menipis seperti Taper
  di Procreate. Bagian ujung ditahan sebentar dan diruncingkan saat pena diangkat; selama menggambar tetap tampil
  penuh. Tinta Studio dan Kaligrafi Basah memakainya bawaan.

## Tambahan 0.1.107: Studio Kuas seperti Procreate (bagian 1)

**Studio Kuas** kini bertab seperti Brush Studio Procreate: Jalur goresan · Stabilisasi · Runcing · Bentuk ·
Tekstur · Cat air · Dinamika · Dinamika warna · Pena · Properti.
- **Jalur goresan:** Getaran jarak, Getaran lateral (tegak lurus goresan), Getaran linear (searah goresan),
  Memudar (fall off: goresan mulai pekat lalu memudar).
- **Runcing:** Runcing di awal/akhir, Opasitas runcing, Ujung (lancip ↔ tumpul).
- **Bentuk:** Jumlah cap per titik (1–16) dan getarannya, Putaran acak tiap goresan, Balik X/Y, Kebulatan yang
  ikut tekanan/kemiringan, getaran kebulatan tegak/mendatar.
- **Dinamika:** Kecepatan → ukuran / opasitas (−100%…+100%) dan → jarak cap; getaran ukuran/opasitas.
- **Dinamika warna:** getaran per cap dan per goresan (rona, saturasi, lebih terang, lebih gelap, warna kedua),
  warna menurut tekanan dan kemiringan pena. **Warna kedua** diatur di panel Warna (kotak "Kedua": ketuk = tukar,
  tahan = pakai warna sekarang).
- **Pena:** **Kurva tekanan per kuas** (ketuk = tambah titik, seret, ketuk titik = hapus), **Bleed** tekanan dan
  kemiringan (tekanan ringan/pena miring hanya menampakkan bagian pekat bentuk/tekstur), **Sudut mulai kemiringan**.
- **Properti:** **Hadap layar** (orient to screen), ukuran/opasitas maks-min, aliran, kekuatan baur.

**Pustaka kuas:**
- **Cari kuas** di semua daftar (nama kuas atau nama daftar).
- Perpustakaan **Bawaan** dan **Kuasku & impor**; **+ Daftar baru**; tahan kuas → **Pindahkan / Salin ke daftar…**;
  tahan daftar → **Ekspor daftar (.wkuas)** ke Download/WInote, bisa diimpor lagi lewat Impor kuas.
- **Sinkron:** kuas (pengaturan, daftar, gambar ujung/tekstur impor) ikut **cadangan WInote** dan digabung saat
  dipulihkan di tablet lain.
- **28 kuas bawaan baru** di daftar Pena, Spidol, Pastel & Arang, Lettering, Komik, Desain, Grunge, Kreatif (plus
  Pensil Mekanik dan Pensil Arsir), memakai dinamika baru di atas.

## Tambahan 0.1.108: Studio Kuas seperti Procreate (bagian 2)

Tab baru di Studio Kuas: **Rendering · Wet Mix · Kuas ganda**.
- **Rendering:** mode **Glaze ringan / merata / intens / berat** dan **Blending merata / intens**, **Tepi basah**,
  **Tepi terbakar** (beserta mode campurnya), **Mode campur kuas** (26 mode seperti mode layer), **Campuran
  luminans**, **Ambang alfa**, Aliran.
- **Wet Mix (cat basah):** **Pengenceran, Muatan cat, Daya tempel (attack), Tarikan (pull), Gradasi tekstur, Kabur**,
  getaran kabur dan getaran kebasahan. Kuas Wet Mix langsung bercampur dengan cat di layer (cat terseret, kuas
  kehabisan cat sepanjang goresan); satu goresan tetap satu langkah urungkan.
- **Kuas ganda:** pilih kuas kedua dari pustaka; kuas kedua menggores di jalur yang sama dan menjadi topeng goresan
  (Irisan, Gabung, Kurangi, Selisih, Gelapkan, Terangkan) dengan ukuran sendiri. Pratinjau kuas ikut menampilkannya.
- **Kuas bawaan baru:** Gouache Basah, Minyak Basah, Akrilik Kering, Pembaur Basah, Cat Air Campur (Wet Mix); Tinta
  Terbakar, Tinta Tegas Bertekstur, Spidol Tepi Basah, Bayangan Multiply, Cahaya (rendering); Kapur Ganda, Kuas
  Bertekstur Ganda (kuas ganda). **Stabilo** kini rata dan menembus tulisan (multiply) seperti stabilo sungguhan.

## Tambahan 0.1.109: Cat air hidup (merembes)

- Kuas cat air kini **merembes**: selama masih basah, cat terus menyebar keluar mengikuti serat dan lekukan kertas,
  makin tipis di ujung rembesan, melambat saat mengering, lalu kering dengan tepi gelap.
- **Basah di atas basah:** goresan berikutnya (kuas, opasitas, dan layer yang sama) di bagian yang masih basah ikut
  bercampur, termasuk warnanya. Setelah kering, goresan baru menumpuk (glaze) seperti biasa.
- Studio Kuas → **Cat air → Merembes**: *Rembesan* (0 = mati) dan *Lama basah* (0,5–8 detik). Pratinjau kuas
  menampilkan hasil rembesan.
- Cat Air Utama, Cat Air Basah, Detail Cat Air, dan Lapisan Tipis memakainya sejak awal.
- Satu goresan tetap satu langkah urungkan. Urungkan, ganti kuas/opasitas/layer, atau alat lain membuat cat yang masih
  basah langsung kering apa adanya.

## Tambahan 0.1.110: Pangkas & ubah ukuran kanvas, info kanvas, jendela referensi, time-lapse

- **Aksi › Kanvas › Pangkas & ubah ukuran:** ubah ukuran kanvas setelah karya dibuat. Seret bingkai atau isi Lebar,
  Tinggi, dan Geser X/Y; pilihan cepat Persegi, Tengah, 50 %, 200 %, Asli. *Ubah skala isi* = gambar ikut
  membesar/mengecil; tanpa itu kanvas dipangkas atau diperluas. Riwayat urungkan dikosongkan setelah diterapkan.
- **Aksi › Kanvas › Info kanvas:** ukuran piksel dan cetak, DPI, jumlah layer dan batasnya, waktu menggambar, jumlah
  goresan, tanggal dibuat, ukuran berkas.
- **Jendela referensi:** jendela kecil mengambang berisi kanvas ini (untuk melihat keseluruhan saat memperbesar) atau
  gambar contekan dari Galeri. Geser lewat judulnya, ubah ukuran di sudut kanan-bawah, cubit untuk perbesar, ketuk dua
  kali untuk kembali, tahan untuk mengambil warna.
- **Time-lapse:** proses menggambar direkam otomatis (Aksi › Time-lapse, bisa dimatikan per karya). *Putar ulang*
  memutar videonya; *Ekspor lengkap* atau *Ekspor 30 detik* menyimpan MP4 ke Galeri › Movies/WInote.
  Rekaman bisa dihapus untuk mulai lagi.

## Tambahan 0.1.111: Animation Assist, Page Assist, profil warna, melukis model 3D, Face Paint

- **Animation Assist** (Aksi › Animasi & halaman): tiap layer (atau grup) jadi satu frame, berurutan dari bawah ke
  atas. Garis waktu di bawah kanvas: putar/jeda, *+ Frame*, ketuk frame untuk memilih, ketuk lagi untuk *Tahan*
  (frame tampil lebih lama), *Duplikat*, *Hapus*. Pengaturan: Ulang / Bolak-balik / Sekali, frame per detik,
  jumlah dan kepekatan onion skin (sebelumnya merah, sesudahnya hijau), campur frame utama, frame pertama jadi latar,
  frame terakhir jadi latar depan. Ekspor **GIF** (Pictures/WInote) atau **MP4** (Movies/WInote).
- **Page Assist:** tiap layer/grup jadi satu halaman (komik, buku); jajaran halaman di bawah kanvas, dan **Ekspor PDF
  semua halaman** ke Download/WInote.
- **Profil warna** (saat membuat kanvas, atau Info kanvas › Ganti): **sRGB**, **Display P3** (gamut luas; di layar
  yang mendukung kanvas tampil dalam P3, PNG/JPG/PSD membawa profil P3), dan **CMYK (cetak)**: kanvas tampil seperti
  hasil cetak offset kertas coated, panel Warna menunjukkan persentase tinta C M Y K dan memperingatkan warna di luar
  gamut cetak (ketuk *Pakai* untuk warna tercetak terdekat), ekspor **TIFF CMYK** untuk percetakan. CMYK ini
  perkiraan dari model cetak, bukan profil ICC hasil ukur percetakan tertentu.
- **Melukis model 3D** (Kanvas baru › Model 3D): buka **GLB**, atau **OBJ** + MTL + gambar tekstur sekaligus. Lukis
  langsung di model; geser dari luar model untuk memutar, dua jari untuk perbesar dan menggeser. *Tekstur 2D* membuka
  teksturnya dengan semua alat biasa. Model tanpa peta UV memakai proyeksi kotak otomatis. **Ekspor model 3D (GLB)**
  bertekstur ke Download/WInote. USDZ belum didukung (ubah dulu ke GLB/OBJ).
- **Face Paint** (Kanvas baru › Model 3D › Mulai Face Paint): melukis di wajah sendiri lewat kamera depan. Wajah
  dikenali di tablet dengan ML Kit (tanpa internet, gambar kamera tidak disimpan), cat menempel dan ikut bergerak.
  *Tekstur 2D* membuka tekstur wajahnya; layer *Peta wajah* (tersembunyi) jadi panduan letak mata, hidung, dan mulut.
  *Foto* menyimpan gambar kamera beserta catnya ke Pictures/WInote.

## Tambahan 0.1.114: Mode Pena penyesuaian, efek yang lebih kuat dan halus

- **Mode Pena** di semua penyesuaian (kecuali Liquify dan Klon): pilih *Pena* di bar penyesuaian, atur efeknya, lalu
  sapukan pena/jari hanya di bagian yang ingin diberi efek (seperti mode Pencil di Procreate). Selama mode Pena,
  penggeser samping mengatur ukuran dan kekuatan sapuan (terpisah dari ukuran kuas); tekanan pena ikut mengatur
  kekuatan. *Hapus efek* (atau ujung penghapus pena)
  menghapus efek dari bagian tertentu, *Hapus semua* mengosongkan sapuan. Urungkan/ulangi (tombol samping atau ketuk
  dua/tiga jari) bekerja per sapuan selama penyesuaian masih terbuka. Penggeser efek tetap bisa diubah setelah
  menyapu. *Seluruh layer* kembali ke efek penuh.
- **Blur Gaussian bertingkat:** radius sampai sepertiga sisi kanvas, dan berapa pun radiusnya hasilnya membaur
  seperti gradien halus (tidak lagi berbayang/bergaris atau masih kontras di nilai maksimum). Penggeser memakai skala
  kuadrat: separuh kiri untuk radius kecil yang teliti, ujung kanan untuk blur yang sangat kuat.
- **Efek lain lebih kuat:** Blur Gerak sampai sepertiga sisi kanvas dan tetap rapat tanpa garis bayangan; Blur
  Perspektif sampai 200%; Pertajam sampai 200% dengan penggeser *Radius*; Bloom lebih terang dengan ukuran sampai
  seperlima kanvas; Noise lebih kontras; Glitch, Halftone, dan Aberasi Kromatik dengan rentang lebih besar.
  Blur kini juga menghormati *Kunci alfa* layer.

## Tambahan 0.1.115: Liquify lebih cepat, mulus, dan natural

- **Liquify dihitung di GPU:** medan pergeseran disimpan di tekstur float dan tiap sapuan dihitung shader, jadi tetap
  ringan walau ukuran sapuan besar atau kanvas besar (kisinya juga lebih rapat: tiap 2 px sampai ±16 MP). Hasil
  dorongan berulang tetap tajam karena gambar asli hanya diambil ulang sekali. Perangkat tanpa framebuffer float
  otomatis memakai cara lama (CPU).
- **Mulus saat pena ditahan:** Putar, Cubit, Kembangkan, Kristal, Tepi, dan Pulihkan bekerja tiap frame (dulu tiap
  30 ms), dan kekuatannya disebar rata di sepanjang jalur pena — jejaknya tidak putus saat pena digerakkan cepat.
- **Momentum** (seperti Procreate): setelah pena diangkat, sapuan berlanjut sebentar dengan kecepatan terakhir yang
  makin melambat. 0% = berhenti saat pena diangkat.
- Putar, Cubit/Kembangkan, Kristal, dan Tepi lebih kuat (Tepi cocok untuk menipiskan garis: sapukan di sepanjang
  garisnya). Penggeser Ukuran memakai skala kuadrat, dan bar Liquify dibuat dua kolom supaya lebih sedikit menutupi kanvas.

## Tambahan 0.1.116: Mode Pena penyesuaian lebih responsif

- Langkah urungkan sapuan disalin langsung di GPU (dulu dibaca ke prosesor tiap selesai menyapu, sehingga ada jeda
  sesaat setelah pena diangkat, makin terasa untuk sapuan lebar).
- Tekanan pena ringan sudah memberi efek penuh; hanya sentuhan sangat ringan yang memberi efek sebagian. Tepi sapuan
  sedikit lebih tegas, jadi bagian yang kena efek sesuai lingkaran pena.
- Saat memilih *Pena* dan efeknya masih 0, kekuatan sedang dipasang otomatis supaya sapuan pertama langsung terlihat.

## Tambahan 0.1.117: Panel penyesuaian bisa disembunyikan

- Tombol **⌃** di kanan atas panel penyesuaian (semua penyesuaian, termasuk Liquify dan Klon) menyembunyikan panel
  menjadi satu baris kecil berisi nama penyesuaian, **Atur** (tampilkan panel lagi), **Batal**, dan **Terapkan**,
  supaya kanvas tidak tertutup.
- Saat memilih **Pena**, panel otomatis disembunyikan; tombol **Hapus efek** tetap ada di baris kecil itu. Ketuk
  **Atur** untuk mengubah kekuatan efek, lalu sembunyikan lagi.

## Tambahan 0.1.118: Impor berlapis, ekspor lengkap, salin-tempel

**Impor berlapis** (galeri › **Impor**)

- **PSD/PSB** (Photoshop, Krita, Clip Studio, Photopea, dll.): tiap layer jadi layer, lengkap dengan nama, opasitas
  (termasuk *fill*), mode campur, tampil/sembunyi, clipping mask, kunci alfa, grup (grup bersarang diratakan ke grup
  teratas; sifat grup dalam ikut diterapkan), masker layer (langsung diterapkan ke piksel), dan DPI. Mendukung 8/16 bit,
  RGB/Grayscale/CMYK. Layer penyesuaian Photoshop dilewati.
- **.procreate**: layer, grup, opasitas, mode campur, tampil/sembunyi, clipping, kunci alfa, masker, warna latar, nama
  karya, dan DPI.
- **PDF**: tiap halaman menjadi satu layer (300 DPI, sisi terpanjang maksimal 4096 px) dan Page Assist menyala bila
  lebih dari satu halaman.
- Foto/gambar biasa tetap bisa diimpor seperti sebelumnya.
- Bila jumlah layer melebihi batas memori perangkat, layer paling bawah digabung menjadi satu layer "Gabungan N layer".

**Ekspor** (panel Aksi)

- **Simpan TIFF** → `Download/WInote` (tanpa latar = TIFF RGBA transparan; dengan DPI dan profil P3 bila karya P3).
- **Ekspor tiap layer: PNG** → satu folder di `Pictures/WInote` berisi `01 Nama layer.png`, `02 …` (ukuran kanvas penuh).
- **Ekspor tiap layer: PDF** → satu PDF di `Download/WInote`, satu halaman per layer.
- **Ekspor animasi GIF / MP4** sekarang bisa tanpa Animation Assist: tiap layer/grup dipakai sebagai satu frame.

**Potong / salin / tempel**

- Geser **tiga jari ke bawah** di kanvas membuka menu **Salin & Tempel**: Potong, Salin, Salin semua (gabungan semua
  layer), Duplikat, Pindahkan (potong ke layer baru lalu langsung bisa digeser), dan Tempel.
- Yang disalin adalah isi pilihan bila ada, atau isi layer aktif. Hasilnya juga masuk papan klip Android, jadi bisa
  ditempel ke aplikasi lain, dan gambar yang disalin dari aplikasi lain bisa ditempel ke WInote (jadi layer baru yang
  langsung bisa diubah posisi/ukurannya).
- Menu yang sama ada di panel Aksi › **Salin & tempel**. Di HyperOS, geser tiga jari ke bawah dipakai sistem untuk
  tangkapan layar; matikan di Setelan › Setelan tambahan › Pintasan gerakan › Ambil tangkapan layar bila ingin memakai
  gerakan ini di WInote.

## Tambahan 0.1.119: Masker layer, referensi, gestur layer, harmoni warna, palet

**Layer**

- **Masker layer** (menu layer › Masker layer): masker abu-abu yang tidak merusak gambar. Hitam menyembunyikan, putih
  menampilkan lagi. Gambar mininya ada di sebelah gambar mini layer; ketuk untuk menggambar di masker (kuas, penghapus,
  ColorDrop, penyesuaian, transformasi), ketuk lagi untuk menunya: Balik masker, Matikan/Nyalakan, Isi putih, Pilih isi
  masker, Terapkan masker, Hapus masker. Masker ikut saat layer dipindah, diduplikat, digabung, ditransformasi, diekspor
  ke PSD (jadi masker layer Photoshop), dan saat PSD/.procreate bermasker diimpor.
- **Referensi** (menu layer › Referensi): garis di layer referensi jadi batas ColorDrop, SwatchDrop, dan pilihan
  otomatis di layer lain, jadi warna bisa diisi di layer terpisah dari garisnya.
- **Balik warna (invert)** dan **Pilih isi layer** (isi layer langsung jadi pilihan, alat Pilihan terbuka).
- **Gestur di panel layer**: geser kanan = pilih beberapa layer; geser kiri = tombol Kunci/Duplikat/Hapus; ketuk dua
  jari = Alpha Lock; cubit dua layer (atau lebih) = gabungkan semua layer di antaranya.

**Warna**

- Tab **Harmoni**: komplementer, komplementer terpisah, analog, triadik, tetradik. Titik besar = warna sekarang, titik
  kecil = pasangannya (ketuk untuk dipakai); "Simpan" menjadikannya palet.
- **Banyak palet**: buat, ganti nama, hapus, jadikan palet utama (tampil ringkas di bawah Cakram/Klasik/Harmoni),
  simpan sebagai .swatches (bisa dibuka Procreate).
- **Impor palet**: ASE (Adobe), ACO (Photoshop), .swatches (Procreate), GPL (GIMP), atau daftar kode hex.
- **Palet dari foto/kamera**: sampai 30 warna utama diambil otomatis.
- **SwatchDrop**: tahan kotak warna palet lalu seret ke kanvas untuk mengisi area dengan warna itu.

## Tambahan 0.1.120: Melengkapi layer, gestur, teks, dan ekspor

**Layer**

- **Ketuk dua jari di layer** = atur opasitas: geser jari ke kiri/kanan di mana saja di kanvas (ada juga penggeser
  di bilah atas), ketuk kanvas untuk selesai. Persis seperti Procreate.
- **Geser dua jari ke kanan di layer** = Alpha Lock (sebelumnya ketuk dua jari).
- Menu layer: **Satukan ke grup dengan layer bawah** (Combine Down) dan **Salin layer** (ke papan klip).

**Gestur**

- **Gosok tiga jari** ke kiri-kanan di kanvas = bersihkan layer aktif (bisa diurungkan; masker kembali putih).
- **QuickMenu**: tahan tombol pipet di bilah samping (atau ketuk empat jari bila dinyalakan di Preferensi). Enam
  tombol aksi cepat; tahan salah satu tombol untuk menggantinya dari 21 aksi (layer baru, duplikat, gabung, bersihkan,
  salin/tempel/potong, balik warna, pilih isi, Alpha Lock, masker, transformasi, pilihan, balik tampilan, pas layar,
  urungkan/ulangi, sembunyikan alat, isi layer, opasitas, referensi).
- Preferensi › **Gestur**: nyalakan/matikan gosok tiga jari, geser tiga jari (Salin & Tempel; bisa dimatikan bila
  bentrok dengan tangkapan layar HyperOS), dan ketuk empat jari = QuickMenu.

**Teks**

- **Impor font TTF/OTF/TTC**: panel teks › kategori **Font saya** › + Impor font. Tahan nama font untuk menghapusnya.

**Ekspor**

- **Ekspor animasi PNG (APNG)**: warna penuh dan tepi halus, transparan bila latar disembunyikan (melengkapi GIF dan MP4).

## Perbaikan 0.1.121: Gestur di tablet asli

- Batas "telapak tangan" sekarang diukur dalam milimeter fisik: sentuhan dianggap telapak bila lebih lebar dari
  18 mm (ketukan banyak jari: 30 mm). Sebelumnya 60 dp (±9 mm di Xiaomi Pad 7), sehingga ujung jari biasa sering
  diabaikan dan ketuk 2/3/4 jari, cubit, serta tahan jari untuk pipet tidak jalan.
- Cubit/geser/putar kanvas tetap jalan walau pena baru saja dipakai atau sedang melayang di dekat layar.
- Bila HyperOS merebut gestur banyak jari (tangkapan layar tiga jari), muncul petunjuk cara mematikannya.
- Laporan teknis mencatat lebar jari asli dan alasan gestur tidak dihitung, untuk perbaikan berikutnya.

## Perubahan 0.1.122: Gestur tiga jari dan QuickMenu dihapus

- Atas permintaan (tidak jalan di Xiaomi Pad 7 karena HyperOS memakai sentuhan tiga jari untuk tangkapan layar):
  **gosok tiga jari**, **geser tiga jari ke bawah** (menu Salin & Tempel), dan **QuickMenu** (tahan tombol pipet /
  ketuk empat jari) dihapus beserta bagian **Gestur** di Preferensi.
- **Bersihkan layer** kembali jadi tombol: ikon di bilah samping, di bawah Urungkan/Ulangi (bisa diurungkan; pada
  masker, masker kembali putih). Tetap ada juga di menu layer › Bersihkan.
- Ketuk empat jari kembali untuk menyembunyikan/menampilkan alat; tombol pipet kembali hanya untuk pipet.
- **Duplikat ke layer baru** dan **Pindahkan ke layer baru** (dulu hanya di menu tiga jari) sekarang ada di panel Aksi ›
  Salin & tempel, bersama Potong, Salin, Salin semua, dan Tempel.

## Perubahan 0.1.123: Jarak antar cap sampai 1000%

- **Studio Kuas › Jalur goresan › Jarak antar cap** sekarang 1%–1000% (dulu mentok 150%). Penggesernya berskala
  logaritmik: sepertiga pertama 1–10%, sepertiga tengah 10–100%, sepertiga akhir 100–1000%, jadi jarak rapat tetap
  bisa diatur halus. Nilai dibulatkan ke persen bulat.
- Kuas ABR yang jarak capnya di atas 150% (Photoshop membolehkan sampai 1000%) kini diimpor apa adanya.
- Kuas campur (smudge) dan cat basah tetap memakai jarak rapat agar warnanya mengalir.

## Perubahan 0.1.124: Baur mengikuti kuas, cat air bisa dibaurkan halus

- **Alat Baur sekarang mengikuti kuas yang dipilih.** Bentuk ujung dan tekstur kuas ikut menentukan bagian yang
  terbaur (kuas bertekstur menghasilkan baur bertekstur). Kuas **cat air** tidak lagi menyeret cat seperti digosok:
  cat di bawah kuas larut dan menyatu halus dengan warna di sekitarnya, tepinya melembut, dan tekstur kertas/granulasi
  tetap ada (seperti Wet Blender di Procreate).
- Pengaturan baru di Studio Kuas › Properti: **Larut saat dibaurkan** (0% = menyeret seperti dulu, 100% = larut penuh).
  Bawaannya otomatis menurut jenis kuas: cat air 85%, cat basah (Wet Mix) sebagian, airbrush 40%, kuas lain menyeret.
  Ada tombol **Kembalikan ke otomatis**.
- **Kuas pembaur** (sakelar di Properti): dengan alat Kuas pun kuas itu tidak menambah warna, hanya membaurkan.
- Kuas baru **Pembaur Cat Air** (kategori Cat Air): larut penuh dan sudah berupa kuas pembaur, jadi bisa dipakai
  langsung dari alat Kuas maupun alat Baur untuk menyatukan dua warna cat air dengan halus.

## Perubahan 0.1.125: Selotip hafalan di catatan

- Alat baru **Selotip** di bilah alat catatan (di sebelah Bentuk): tempelkan selotip di atas tulisan, lalu **ketuk
  selotip untuk membuka** (jadi tembus pandang, isinya terbaca) dan **ketuk lagi untuk menutup**. Cocok untuk
  menghafal dan latihan soal. Ketukan bisa dengan jari atau pena, di alat mana pun (juga di mode baca); dengan pena,
  menarik garis di atas selotip tetap menulis seperti biasa.
- **Bentuk**: Lurus (pita mengikuti arah tarikan, otomatis lurus bila hampir mendatar/tegak), Bebas (pita mengikuti
  jalur tarikan), Kotak, Kotak tumpul, Lingkaran, Segitiga, Belah ketupat, Segi enam, Bintang, dan Hati.
- **Warna** (8 warna selotip + warna sendiri) dan **ketebalan** (untuk pita lurus/bebas) diatur seperti alat lain.
- **Tutup semua / Buka semua / Lepas semua** selotip di halaman. Lepas semua bisa diurungkan.
- Selotip bisa dipilih (alat Pilih) untuk digeser, diputar, diubah ukurannya, diganti warnanya, atau dihapus;
  penghapus juga melepas selotip yang tersapu. Keadaan buka/tutup tiap selotip ikut tersimpan.

## Perubahan 0.1.126: Impor font lebih andal

- **Semua jenis berkas bisa dipilih** saat menambah font di catatan (dulu dipilih menurut jenis berkas, sehingga di
  sebagian perangkat berkas .otf tampil abu-abu dan tidak bisa diketuk).
- Font **dikenali dari isinya**, bukan dari nama berkas: nama ganda seperti `NanaFont-Regular.ttf.otf`, berkas
  tanpa ekstensi, atau .otf yang isinya TrueType tetap terbaca. Catatan dan gambar memakai pengenal yang sama.
- **Font web WOFF** diubah otomatis ke TTF/OTF. **ZIP** (mis. unduhan Google Fonts) dibuka langsung: bila ada folder
  `static`, yang diambil gaya dasar (Regular, Bold, Italic, BoldItalic).
- Pesan yang jelas bila berkasnya bukan font (PDF, gambar, RAR, WOFF2, ZIP tanpa font) atau tidak bisa dibaca
  Android, dan rinciannya dicatat di laporan teknis untuk pemeriksaan.
- Di catatan, font yang ternyata tidak bisa dibaca Android tidak lagi "berhasil" ditambahkan diam-diam.

## Perubahan 0.1.127: Kuas khat Arab

- **Catatan:** alat baru **Qalam** di baki alat (setelah Kuas), untuk menulis huruf Arab. Ujungnya pipih dan
  miring ±70° seperti qalam bambu: tarikan mendatar tebal, alif lebih ramping, dan tarikan miring ke kiri bawah
  menipis. Tekanan pena sedikit menambah tebal. Warna dan ukuran diatur seperti pena lain.
- **Gambar:** kategori kuas baru **Khat Arab**: Qalam Naskhi, Qalam Tsuluts (besar), Qalam Tinta Basah (tepi tinta
  sedikit kasar), dan Spidol Khat. Semua memakai sudut ujung yang sama (±70°).

## Perubahan 0.1.129: Gabung kuas (seperti Combine di Procreate)

- Kuas **Huruf Gelembung**, **Gelembung Garis Tebal**, dan pengaturan **Garis tepi menyatu** dari 0.1.128 dihapus,
  diganti fitur **Gabung kuas** seperti di Procreate.
- Di daftar kuas ketuk **Gabung kuas** (atau tahan lama sebuah kuas → **Gabungkan dengan kuas lain…**), ketuk dua
  kuas, lalu **Gabungkan**. Kuas pertama jadi kuas utama, kuas kedua tersimpan di dalamnya. Seperti Procreate, kuas
  buatan sendiri yang digabung menjadi satu kuas gabungan; kuas bawaan tetap ada.
- Studio Kuas untuk kuas gabungan punya pilihan **Kuas utama / Kuas kedua**: kuas kedua bisa diatur sendiri (jalur,
  runcing, bentuk, tekstur, dinamika, pena, properti), dengan **Cara gabung** (Irisan, Gabung, Kurangi, Selisih,
  Gelapkan, Terangkan) dan **Ukuran kuas kedua** dibanding kuas utama.
- **Kuas garis tepi** seperti di video Procreate: duplikat Monoline dua kali, gabungkan kedua salinannya, pilih Cara
  gabung **Kurangi**, lalu kecilkan ukuran kuas kedua (atau ketuk **Jadikan garis tepi**). Garis yang bersilangan
  dalam satu goresan menyatu.
- **Pisahkan kuas** (di Studio bagian Kuas ganda, atau tahan lama kuasnya) mengembalikan kuas gabungan jadi dua kuas.
- Kuas gabungan ikut tersimpan, diekspor (.wkuas), dan diimpor lengkap dengan gambar ujung/tekstur kuas keduanya.

## Perubahan 0.1.130: Warna berbeda untuk kuas gabungan

- Studio Kuas › **Kuas ganda** (kuas gabungan) punya bagian **Warna**: **kuas utama** bisa *Ikut warna aktif* atau
  *Warna sendiri*; **kuas kedua** bisa *Topeng saja* (seperti sebelumnya, hanya membentuk goresan), *Ikut warna
  aktif*, atau *Warna sendiri*. Warna sendiri dipilih dari palet atau diambil dari warna aktif.
- Bila kuas kedua ikut mewarnai, catnya menimpa cat kuas utama. Dengan cara gabung **Kurangi**, bagian tengah
  goresan terisi warna kuas kedua: misalnya garis tepi merah dengan isi kuning.
- Pratinjau kuas di daftar menampilkan dua warnanya. Saat kuas gabungan dipisah, kuas utama tetap berwarna sendiri
  dan bisa dikembalikan ke warna aktif di Studio › Properti.

## Perubahan 0.1.131: Garis tepi menyatu kembali, dengan warna garis tepi dan warna isi sendiri-sendiri

- Kuas **Huruf Gelembung** dan **Gelembung Garis Tebal** (kategori Lettering) dan pengaturan **Garis tepi menyatu**
  dikembalikan: goresan yang bertemu atau bersilangan, walau digambar terpisah (mis. huruf X atau T dari dua goresan),
  garis tepinya menyambung dan tidak bertumpuk. Gabung kuas (0.1.129–0.1.130) tetap ada.
- Pengaturannya sekarang di bagian Studio Kuas sendiri, **Garis tepi** (paling atas untuk kuas yang memakainya):
  tebal garis tepi, **Warna garis tepi** (ikut warna aktif atau warna sendiri), dan **Warna isi** (ikut warna aktif
  atau warna sendiri dari palet warna muda dan warna tegas). Jadi garis tepi dan isinya bisa dibuat berbeda warna,
  misalnya garis tepi merah dengan isi kuning.
- Pratinjau kuas di daftar menampilkan garis tepi dan warna isinya.

## Perubahan 0.1.132: Kuas Latar Cat Air

- Kuas baru di kategori **Cat Air**: **Latar Cat Air** (kuas sangat besar untuk latar cat air seperti kuas
  "background" cat air Procreate: beberapa sapuan menutup kanvas dengan awan pekat-pucat, bercak backrun, dan urat
  air) dan **Bercak Cat Air** (versi lebih kecil untuk menambah awan atau bercak gelap).
- Fitur tambahan untuk kuas itu, bisa dipakai di kuas mana pun lewat Studio Kuas:
  - Bentuk › Ujung kuas **Bercak cat air**: bercak bertepi bergelombang seperti kembang kol, dalamnya belang.
  - Tekstur **Awan cat air**: tekstur latar cat air (awan, bercak backrun dengan tepi gelap tipis, urat air, serat
    pigmen) yang menyatu di kanvas, jadi sapuan yang bersambung tetap satu pola.

## Perubahan 0.1.133: Perbaikan garis tepi menyatu di atas gambar

- Garis tepi kuas Huruf Gelembung (dan kuas lain dengan Garis tepi menyatu) hilang bila digambar di layer yang sudah
  berisi gambar atau cat (mis. logo yang diimpor): yang tampak hanya isinya. Penyebabnya, garis tepi digambar di
  belakang semua cat yang sudah ada. Sekarang garis tepi tampil di atas gambar dan cat biasa, dan hanya tersembunyi
  di dalam isi gelembung lain (isi gelembung diberi tanda alfa 254/255 yang tidak terlihat), jadi goresan yang
  bersilangan tetap menyatu.
- Gelembung yang digambar dengan versi sebelumnya belum punya tanda itu, jadi goresan baru tidak menyatu dengannya.

## Perubahan 0.1.134: Edit PDF di catatan, nomor halaman, dan penanda bacaan terakhir

Kelompok baru **PDF** di bilah fitur (Pilih teks, Formulir, Tanda tangan, Putar, Gabung PDF, Ekspor hal.):

- **Pilih teks PDF**: ketuk kata untuk memilihnya, ketuk lagi untuk satu baris, atau tarik di atas teks. Teks asli
  PDF dibaca langsung dari berkasnya (PdfBox), jadi pilihan pas dengan hurufnya. Bilah aksi di atas halaman:
  **Stabilo** (warna dipilih di bilah alat), **Garis bawah**, **Coret**, **Salin**, **Satu baris**, dan **Ubah teks**.
- **Ubah teks asli PDF**: tulisan aslinya ditutup dengan warna kertas di bawahnya, lalu teks baru ditaruh tepat di
  garis yang sama dengan ukuran, jenis huruf (serif/tanpa serif) dan tebal yang mirip. Di dialognya teks lama sudah
  terpilih semua (langsung ketik untuk mengganti, atau ketuk untuk menyunting sebagian). Teks satu baris yang jadi
  lebih panjang tetap satu baris (melebar ke kanan sampai tepi halaman), tidak turun menimpa baris di bawahnya. Penutup dan teks baru
  dikelompokkan, jadi bisa dipindah, diurungkan, atau dihapus sekaligus. Kosongkan teksnya untuk menghapus tulisan.
- **Isi formulir**: kolom formulir PDF (AcroForm) ditandai kotak tipis. Ketuk kolom teks untuk mengisi, kotak centang
  untuk mencentang, pilihan untuk memilih. Kolom tanda tangan membuka papan tanda tangan.
- **Tanda tangan**: gambar tanda tangan sekali, simpan, lalu tempel di halaman mana saja. Tanda tangan tersimpan
  muncul lagi di daftar untuk dipakai ulang.
- **Putar** halaman PDF 90° searah jarum jam (coretan, stabilo, gambar, dan tanda tangan ikut berputar). Teks ketik
  tidak bisa ikut berputar (tetap tegak, hanya digeser), jadi bila halaman sudah berisi teks ketik muncul pertanyaan
  dulu. Paling pas: putar halaman dulu, baru isi atau ubah teksnya. **Gabung PDF** menambahkan halaman
  dari berkas PDF lain ke catatan ini. **Ekspor hal.** bisa mengambil sebagian halaman saja (mis. `1-3, 5`) jadi PDF baru.

**Nomor halaman** (kelompok Halaman → Nomor hal.): tampil di setiap halaman dan ikut terekspor. Bisa diatur posisinya
(bawah tengah/kanan/kiri, atas tengah/kanan), formatnya (`1`, `Hal. 1`, `1 / 12`, `- 1 -`), mulai dari nomor berapa,
ukuran huruf, dan halaman pertama boleh tanpa nomor.

**Penanda bacaan terakhir**: di mode baca, halaman yang sedang dibaca disimpan otomatis. Saat masuk mode baca lagi,
muncul "Terakhir dibaca: halaman N · Lanjutkan". Halaman itu diberi pita merah di pojok kanan atas. Tombol pita di
chip Mode baca menandai halaman ini secara manual.

## Perubahan 0.1.135: Orientasi halaman, putar tulisan terpilih, menu selotip lebih ringkas

- **Orientasi halaman** (kelompok Halaman → **Orientasi**): pilih **Tegak** atau **Mendatar**, untuk **halaman ini** atau
  **semua halaman**. Arahnya tersimpan bersama catatan, jadi tidak kembali tegak saat catatan ditutup lalu dibuka lagi.
  Halaman baru ikut arah halaman sebelumnya. Bisa juga lewat menu tahan di gambar kecil halaman ("Jadikan mendatar" /
  "Jadikan tegak"). Ukuran kertas tetap, hanya lebar dan tingginya bertukar; tulisan yang sudah ada tidak ikut berputar
  (yang jatuh di luar kertas tetap tersimpan dan muncul lagi bila arahnya dikembalikan). Halaman PDF mengikuti arah
  PDF-nya; untuk itu pakai PDF → Putar. Memutar tampilan dengan dua jari (tombol Luruskan) tetap hanya cara melihat.
- **Putar tulisan yang dipilih**: lingkari tulisan tangan dengan alat Pilih, lalu seret lingkaran di atas kotak pilihan
  untuk memutarnya ke sudut berapa saja (miring), menempel tiap 15° supaya mudah pas tegak lurus. Tombol **Putar 90°**
  di bilah pilihan memutar 90° searah jarum jam tiap ketukan. Benda yang bisa diputar (gambar, stiker, selotip) ikut
  berputar; teks ketik di dalam pilihan tetap tegak dan hanya berpindah tempat. Bisa diurungkan.
- **Menu selotip**: tombol **Tipe** hanya berisi **Lurus** dan **Bebas**; bentuk bidang (Kotak, Kotak tumpul, Lingkaran,
  Segitiga, Belah ketupat, Segi enam, Bintang, Hati) pindah ke tombol **Bentuk** tersendiri. Tombol yang sedang dipakai
  disorot.

## Perubahan 0.1.162: Stabilisasi per kuas

- Tiap kuas di catatan (pena, pensil, kuas, spidol, stabilo, cat air, Qalam) punya pengaturan **Stabilisasi** 0–10.
  Ketuk kuas yang aktif → tombol **Stabil** di sebelah ketebalan → geser. 0 = mati (langsung mengikuti tangan).
- Cara kerjanya seperti tali: ujung kuas baru bergerak bila pena sudah menjauh sepanjang tali, lalu ditarik ke arah
  pena. Getaran tangan hilang dan lengkungan (misalnya kaligrafi) jadi mulus. Saat pena diangkat, goresan otomatis
  disusulkan sampai titik terakhir pena.
- Disimpan terpisah per kuas, misalnya Qalam 7 sementara pena tetap 0. Tidak berlaku saat memakai penggaris.
- Ruang gambar sudah punya StreamLine dan Stabilisasi sendiri per kuas (Studio kuas → Stabilisasi).

## Perubahan 0.1.161: Tepi goresan Qalam halus

- Goresan **Qalam** (kaligrafi Arab) kini bertepi halus di semua ukuran. Sebelumnya, terutama pada ukuran besar dan
  tarikan tipis (alif, ra), tepinya bergerigi seperti gergaji karena ujung qalam di tiap titik sedikit menonjol dari
  jejaknya. Sekarang tiap ruas diisi selubung kedua ujung qalam, jadi tepinya menyambung rata. Goresan lama ikut halus
  karena digambar ulang dengan cara baru.

## Perubahan 0.1.160: Sapuan ganti halaman hanya di Mode baca

- Saat **menyunting**, sapuan ke kiri/kanan tidak lagi mengganti halaman (supaya tidak berpindah halaman tanpa
  sengaja saat menulis atau menggeser). Pindah halaman lewat tombol **‹ ›**, ketuk **nomor halaman** (daftar halaman),
  atau ketuk halamannya langsung di daftar halaman samping. Halaman langsung berganti tanpa animasi buku.
- Di **Mode baca** tetap seperti buku: sapu ke samping untuk membalik halaman, dengan animasi lembaran terbalik.
- Di HP saat layar penuh (menyunting), tombol halaman kini ikut tampil di atas bilah alat.
- Catatan berdampingan mengikuti aturan yang sama: sapuan membalik halaman hanya bila catatan sampingnya dikunci
  (hanya baca) atau sedang Mode baca.

## Perubahan 0.1.159: Kunci posisi objek dan banyak penanda bacaan

- **Kunci posisi**: pilih gambar, tabel, mind map, bingkai, stiker, teks, atau tulisan, lalu ketuk **Kunci** di bilah
  pilihan (atau tahan → Kunci). Yang terkunci tidak bisa tergeser, berubah ukuran, terputar, atau terhapus penghapus,
  jadi aman ditulisi di atasnya. Isinya tetap bisa disunting (mengetik di sel tabel, ide mind map, teks). Saat dipilih
  tampak gembok di pojoknya; ketuk **Buka kunci** untuk menggesernya lagi. Bisa diurungkan dan tersimpan.
- Laso tidak ikut memilih benda terkunci bersama yang lain (misalnya gambar latar di bawah tulisan). Salinan
  (Duplikat, Tempel) tidak ikut terkunci.
- **Penanda bacaan di Mode baca**: bisa banyak, masing-masing dengan **keterangan** dan **warna**.
  - Ikon penanda (+) di bilah Mode baca: penanda menempel di tepi kanan halaman, setinggi bagian yang sedang dibaca.
  - **Tahan jari** di halaman: penanda tepat di tempat itu.
  - Ketuk penanda di halaman untuk membaca keterangannya, mengubahnya, atau **menghapusnya**.
  - Ikon **Daftar penanda** (dengan jumlahnya): semua penanda urut halaman; ketuk untuk loncat ke sana, ikon pensil
    untuk mengubah, ikon tempat sampah untuk menghapus, atau **Hapus semua**.
  - Penanda disimpan bersama catatan (ikut sinkron Google Drive). Pita merah "terakhir dibaca" yang lama diganti
    penanda ini; tawaran "Terakhir dibaca: hal. … Lanjutkan" tetap ada.

## Perubahan 0.1.158: Bilah Mode baca rapi di HP

- Di HP, bilah **Mode baca** di atas halaman (juga saat layar penuh) kini ramping dan selalu satu baris. Sebelumnya
  tulisan **Sunting** turun per huruf sehingga bilahnya menjadi lonjong besar dan menutupi halaman.
- Di layar sempit tulisan "Mode baca" diganti ikon buku saja, lalu nomor halaman, tombol keluar layar penuh, tandai
  bacaan, Papan tulis, dan **Sunting**. Bila tetap tidak muat (huruf diperbesar), bilahnya bisa digeser ke samping.
- Penanda **Terakhir dibaca** juga dibuat satu baris.

## Perubahan 0.1.157: Ide mind map bisa diketuk dengan alat Pilih

- Dengan alat **Pilih** (panah), ketuk sebuah **ide** mind map: ide itu langsung terpilih dan bisa disunting (Ketik,
  + Cabang, Warna, Penjelasan, ...), sama seperti saat memakai pena. Sebelumnya ketukan selalu memilih seluruh mind map
  dan harus lewat "Ubah mind map" dulu.
- Ketuk **tempat kosong** di dalam mind map untuk memilih seluruh mind map (Presentasikan, Duplikat, Hapus, ...).
- **Geser** dari mana saja di mind map tetap memindahkan seluruh mind map. Alat Pilih tetap aktif sesudah selesai.

## Perubahan 0.1.156: Kartu penjelasan bermedia dan bergaya

Jendela **Penjelasan** (pilih ide saat menyunting mind map) kini punya pratinjau kartu yang ikut berubah, dan:

- **Gambar, GIF, atau video**: GIF disimpan apa adanya dan **bergerak** saat presentasi (Android 9 ke atas; di bawahnya
  diam). **Video** (paling besar 100 MB) diputar berulang **tanpa suara** saat kartunya muncul; ketuk **ikon suara**
  di pojok video (atau tombol M di keyboard) untuk bersuara.
- **Suara**: rekam langsung di jendela kartu (● Rekam suara) atau pilih berkas suara (M4A, MP3, ...). Diputar sekali
  saat kartu muncul; ikon suara di pojok kartu bergelombang selama diputar, ketuk untuk mengulang atau menghentikan
  (tombol S di keyboard). Bisa didengarkan dulu di jendela kartu.
- **Bingkai** untuk gambar/GIF/video di kartu, sama seperti bingkai di catatan: 18 bentuk (lingkaran, hati, awan,
  balon kata, Polaroid, Film, ...) dan **tepi pudar** (Tegas, Sedikit, Sedang, Banyak).
- **Bentuk kartu**: Tumpul, Kotak, Bulat, Balon kata (ekornya menunjuk ke idenya), Kertas tempel (sedikit miring,
  sudut terlipat), Tiket.
- **Warna kartu**: 9 warna siap pilih atau warna lain; kartu gelap otomatis bertulisan putih.
- **Gambar latar kartu**: kartu memakai gambar sendiri sebagai latar, dengan pilihan Gambar jelas, Sedang, atau Samar
  supaya tulisannya tetap terbaca.
- Semua berkas kartu ikut tersimpan, tersinkron, dan ikut tersalin saat mind map disalin ke catatan lain. Versi
  WInote yang lebih lama tetap bisa membuka mind map ini (kartunya tampil tanpa tambahan baru).

## Perubahan 0.1.155: Petunjuk kartu hafalan

- Petunjuk di Kartu hafalan yang masih kosong kini menunjuk letak Selotip yang benar: ketuk alat tulis sekali lagi →
  Selotip (sebelumnya masih menyebut Sisipkan → Selotip).

## Perubahan 0.1.154: Rumus di tabel dan dua catatan berdampingan

- **Rumus di sel tabel**, seperti di Word/Excel: isi sel yang diawali **=** dihitung dan hasilnya yang tampil. Ketuk dua
  kali sel, lalu **Rumus** di bilah sel: pilih cepat (Jumlah di atas, Jumlah di kiri, Rata-rata, Terbesar, Terkecil,
  Banyak angka, Kalikan sel di kiri) atau tulis sendiri, dengan hasilnya langsung terlihat. Ketuk sel di peta kecil
  tabel untuk memasukkan namanya.
  - Nama sel: huruf kolom + nomor baris (A1, B5), rentang **B2:B6**. **ATAS, BAWAH, KIRI, KANAN** = semua angka di arah
    itu. Fungsi: SUM/JUMLAH, AVERAGE/RATA-RATA, MIN, MAX, COUNT, PRODUCT, ROUND, ABS. Hitungan + − × ÷ ^ dan %
    (boleh `x` untuk kali dan `:` untuk bagi). Isi fungsi dipisah titik koma: `=ROUND(B2/3;0)`.
  - Angka ditulis cara Indonesia (150.000; 2,5). "Rp", "$", satuan (50 kg), dan persen (10%) dikenali; jumlah harga
    ber-Rp tampil ber-Rp, dan 50 kg × Rp3.000 = Rp150.000.
  - Angka diubah, hasilnya ikut berubah (bahkan selagi mengetik). Selama sel berumus diketik, rumusnya yang tampil.
  - Kesalahan tampil jelas: #BAGI 0, #SEL? (sel di luar tabel), #MELINGKAR (rumus saling menunjuk). Rumus yang
    tidak terbaca tetap tampil apa adanya (teks biasa yang kebetulan diawali "=" tidak berubah), dan jendela Rumus
    menjelaskan apa yang salah.
  - Baris/kolom ditambah atau dihapus: nama sel di rumus ikut bergeser; baris yang disisipkan tepat di atas baris
    jumlah ikut terjumlah.
  - **Jumlahkan**: pilih beberapa sel (seret, atau pegangan kolom), ketuk Jumlahkan; rumus jumlahnya ditaruh di sel
    tepat di bawahnya (baris baru bila sudah terisi). Satu baris dipilih: di sel kanannya.
  - Hasil rumus ikut di pencarian, ekspor PDF/gambar, dan Word (Word menerima hasilnya, bukan rumusnya).
- **Dua catatan berdampingan** (Alat → **Berdampingan**; di HP menu ⋮ → Catatan berdampingan): pilih catatan lain,
  misalnya PDF kontrak, untuk tampil di samping catatan yang sedang ditulis. Layar mendatar: kiri-kanan; tegak:
  atas-bawah.
  - Catatan di samping bisa ditulisi pena (alat, warna, dan tebal sama dengan catatan utama), digeser/diperbesar
    dengan jari, dan dibalik halamannya; link dan rekaman bisa dibuka. Mengetik dan memilih tetap di catatan utama.
  - Bilah atasnya: ganti catatan (ketuk judul), ◀ halaman ▶, urungkan, **kunci** (hanya baca, supaya tidak tercoret),
    **tukar** (yang di samping jadi catatan utama), tutup.
  - Garis pembatas bisa diseret (ketuk dua kali: kembali setengah-setengah). Pasangan catatannya diingat, jadi saat
    catatan dibuka lagi yang di samping ikut terbuka.

## Perubahan 0.1.153: Presentasi mind map ala Prezi

- **Presentasikan mind map**: pilih mind map lalu ketuk **Presentasikan** (atau tombol yang sama di bilah mind map
  saat menyunting). Layar penuh dengan kamera yang terbang dan zoom: dimulai dari ide utama, lalu cabang-cabangnya
  tumbuh satu per satu (garis memanjang, kotak ide muncul melenting), kamera masuk ke tiap ide dan mundur lagi saat
  pindah ke cabang lain, dan diakhiri dengan seluruh peta.
- **Kartu penjelasan per ide**: saat menyunting mind map, pilih ide lalu ketuk **Penjelasan** untuk mengisi teks dan
  gambar. Ide yang berpenjelasan diberi tanda kecil. Saat dipresentasikan, kamera mendekat, peta di belakangnya
  meredup, dan kartunya muncul di samping ide itu.
- **Urutan otomatis**: mengikuti mind map, cabang ide utama searah jarum jam (kanan atas ke bawah, lalu kiri). Ketuk
  dua kali ide mana saja untuk langsung loncat ke sana (ketuk sekali tetap lanjut, jadi tidak melompat tanpa sengaja).
  Ketuk kanan/kiri, geser, →/←, Page Up/Down, atau klik presenter untuk
  maju/mundur; pena jadi laser; ikut tampil di proyektor bila tersambung.
- **"Presentasi" diganti nama jadi "Papan tulis"** (Alat → Papan tulis): halaman tetap bisa ditulisi sambil tampil di
  proyektor, berbeda dengan Putar slide yang memutar animasi.
- **Transisi** kini juga ada di grup **Halaman** (di HP: menu ⋮ → Transisi halaman).
- Slide yang belum dibuka gambarnya kini menunggu gambarnya terbuka, jadi tidak ada slide yang tampil tanpa gambar.

## Perubahan 0.1.152: Putar slide dengan animasi dan transisi

- **Putar slide** (Alat → Putar slide, atau "Putar dari sini" di bilah Animasi; di HP lewat menu ⋮): catatan diputar
  layar penuh sebagai slide, satu halaman satu slide. Ketuk sisi kanan, geser ke kiri, atau tekan →/Page Down/Spasi
  untuk lanjut; ketuk sisi kiri, geser ke kanan, atau tekan ←/Page Up untuk kembali. Klik presenter Bluetooth yang
  mengirim Page Up/Down juga bisa. Ketuk bagian atas layar untuk menu (Keluar, nomor slide, Laser jari, ◀ ▶).
  Pena menjadi laser. Bila proyektor atau monitor tersambung, slide dan animasinya ikut tampil di sana.
- **Animasi masuk per objek** (Alat → Animasi): pilih tulisan, teks, gambar, bingkai, stiker, tabel, atau objek apa pun,
  lalu ketuk **+ Animasi**. Efek: Muncul, Memudar, Membesar, Melenting, Dari kiri/kanan/bawah/atas, Mengusap,
  Berputar, dan **Tertulis** (tulisan tangan muncul seperti sedang ditulis). Tiap efek punya pratinjau bergerak.
- **Langkah**: tiap ketukan memunculkan satu langkah; objek dengan nomor langkah yang sama muncul bersamaan. Nomor
  langkah tampil di dekat objeknya selama mode Animasi menyala.
- **Transisi halaman**: Tanpa, Pudar, Geser, Menutup, Zoom, Balik; bisa untuk satu halaman atau semua halaman.
- Animasi dan transisi ikut tersimpan dan tersinkron; versi lama tetap bisa membuka catatannya (animasinya diabaikan).

## Perubahan 0.1.151: Bingkai foto seperti di Canva

- **Sisipkan → Bingkai** (di HP: menu **Sisipkan → Bingkai foto**) membuka pemilih bingkai dengan 18 bentuk: kotak,
  kotak tumpul, lingkaran, oval, lengkung, daun, segitiga, belah ketupat, segi lima, segi enam, bintang, hati,
  bunga, awan, organik, balon kata, serta bingkai berhias **Polaroid** dan **Film**.
- **Bingkai bertepi pudar**: pilihan "Pudar kotak", "Pudar oval", "Pudar lingkaran", "Pudar hati", "Pudar awan", dan
  "Pudar organik" memudarkan tepi foto sampai bening, sehingga foto tampak menyatu dengan kertas atau latar di
  bawahnya. Bingkai bentuk apa pun bisa dipudarkan lewat tombol **Tepi pudar** (Tegas, Sedikit, Sedang, Banyak).
- **Seret gambar ke dalam bingkai**: di mode Pilih, geser gambar ke atas bingkai. Selama gambar berada di atas
  bingkai, bingkai langsung menampilkan hasilnya dan diberi garis sorot; lepaskan jari, gambar otomatis masuk dan
  memenuhi bingkai (dipotong seperlunya). Gambar yang diseret ke bingkai yang sudah berisi menggantikan isinya.
- Bingkai kosong yang sedang dipilih juga bisa diisi dengan **Isi gambar**, atau dengan menyisipkan gambar biasa.
- **Atur gambar**: geser foto di dalam bingkai untuk memilih bagian yang tampil, cubit atau geser penggeser untuk
  memperbesar; bagian foto di luar bingkai tampil samar selama diatur. **Tengah** mengembalikan letaknya.
- Bilah bingkai juga punya **Ganti gambar**, **Keluarkan** (foto keluar lagi jadi gambar lepas), dan **Bentuk**
  untuk mengganti bentuk tanpa kehilangan fotonya. Semua langkah bisa diurungkan.
- Bingkai ikut tersimpan, tersinkron, diekspor ke PDF/gambar/Word, dan disalin-tempel antarcatatan.

## Perubahan 0.1.150: Widget "Satu catatan" tidak tersentak saat digulir

- Sebelumnya gambar tiap halaman (terutama PDF/hasil pindaian) baru digambar saat widget digulir. Selama itu butir
  tampil "Memuat…" yang lebih pendek, lalu berganti gambar yang lebih tinggi, sehingga daftar tersentak-sentak.
- Sekarang gambar halaman disiapkan sekali saat isi widget dimuat, disimpan di cache, dan dipakai lagi selama
  halamannya tidak berubah. Saat digulir cukup dibaca (beberapa milidetik).
- Gambar halaman disimpan lebih hemat (16-bit, lebar paling besar 600 piksel) supaya banyak butir muat di simpanan
  layar utama, yang hanya sekitar 2 MB; butir yang belum siap tampil polos setinggi aslinya, bukan "Memuat…".
- Pertama kali setelah pembaruan, widget perlu beberapa detik untuk menyiapkan halaman-halamannya.

## Perubahan 0.1.149: Buka dan sunting dokumen Word

- **Buka dokumen Word (.docx dan .doc lama)**: di rak, **Catatan baru → Buka dokumen Word…**, atau dari aplikasi lain
  (WhatsApp, pengelola berkas) lewat **Buka dengan → WInote** / **Bagikan → WInote**. PDF juga bisa dibuka dengan
  cara yang sama.
- Dokumen menjadi catatan dengan kertas seukuran aslinya:
  - Tulisan menjadi teks ketik yang bisa diedit: tebal, miring, garis bawah, coret, ukuran, warna, font (sans/serif/mono),
    perataan, indentasi, jarak baris, daftar berpoin dan bernomor, tab.
  - Paragraf berurutan dengan gaya sama disatukan dalam satu kotak teks, supaya enak disunting.
  - Tabel menjadi tabel WInote: lebar kolom, sel gabungan (ke samping dan ke bawah), warna sel, garis.
  - Gambar ikut; kotak teks Word ikut sebagai paragraf biasa.
  - Isi yang tidak muat pindah ke halaman berikutnya, seperti di Word.
- **Simpan kembali ke Word**: Ekspor → Word → **Seperti halaman** (bawaan untuk catatan dari Word). Teks, tabel, dan
  gambar tetap bisa diedit di Word, di posisi yang sama; coretan pena, stiker, dan benda lain ikut sebagai gambar
  tembus pandang di tempatnya.
- Belum ikut: header/footer, catatan kaki, komentar, kolom koran. Warna/ukuran yang berbeda-beda di dalam satu paragraf
  mengikuti yang paling banyak. Menambah banyak tulisan di tengah halaman tidak otomatis mendorong isi ke halaman
  berikutnya.
- Tab di teks ketik kini berhenti tiap 36 poin (setengah inci) seperti di Word.

## Perubahan 0.1.148: Sinkron lebih andal, gambar ikut

- **Gambar dari ruang gambar ikut sinkron** (isi karyanya, judulnya, dan bukunya). Karya yang sedang dibuka di
  ruang gambar tidak dikirim atau ditimpa sampai ditutup; bila diubah di dua perangkat, versi perangkat lain menjadi
  karya terpisah "… (dari <nama perangkat>)".
- **Sinkron tetap jalan saat aplikasi ditinggalkan**, dengan notifikasi "Sinkron WInote: 12 dari 85". Sebelumnya
  HyperOS membekukan WInote begitu ditinggal, sehingga unggahan pertama yang besar berhenti di tengah jalan.
- **Satu catatan yang gagal tidak menghentikan yang lain.** Sebelumnya, bila satu catatan (misalnya PDF besar)
  gagal terkirim, sinkron berhenti di situ dan catatan sesudahnya tidak pernah terkirim. Sekarang kegagalannya
  dicatat, catatan lain jalan terus, dan yang gagal dicoba lagi semenit kemudian.
- Catatan yang paling baru diubah dikirim/diterima lebih dulu.
- Google Drive: gangguan sesaat (sambungan putus, Drive sibuk, batas kecepatan) dicoba lagi otomatis; berkas besar
  diunggah per 8 MB dan dilanjutkan dari potongan terakhir bila sambungan putus; unduhan juga dilanjutkan.
- Dialog awan menampilkan kemajuan, **jumlah catatan dan gambar di perangkat ini dan di Google Drive**, yang belum
  sama, serta nomor proyek Google Cloud. Jumlah di Google Drive harus sama di semua perangkat; bila berbeda,
  periksa akun Google dan nomor proyeknya.
- Android 13 ke atas: setelah masuk, WInote meminta izin notifikasi (sekali) supaya kemajuan sinkron terlihat.

## Perubahan 0.1.147: Sinkron Google Drive (tahap 1: catatan)

- **Catatan otomatis tersimpan di Google Drive dan muncul di HP/tablet lain** yang memakai WInote dengan akun Google
  yang sama. Nyalakan lewat ikon awan di rak → **Masuk dengan Google**.
- Yang ikut: catatan (halaman, tulisan, gambar sisipan, PDF, rekaman), buku dan sub-buku, sampul, font. Gambar dari
  ruang gambar ikut sejak 0.1.148.
- Kapan sinkron: saat aplikasi dibuka (lalu tiap 4 menit selama dipakai), 15 detik setelah berhenti menulis, saat
  catatan ditutup, dan saat aplikasi ditinggalkan. Bisa juga **Sinkronkan sekarang**.
- Aman dari kehilangan tulisan:
  - Catatan yang dihapus masuk Sampah juga di perangkat lain (masih bisa dipulihkan).
  - Dihapus di satu perangkat tetapi diubah di perangkat lain: yang diubah menang.
  - Isi satu catatan diubah di dua perangkat sebelum sempat sinkron: keduanya disimpan; versi perangkat lain
    menjadi catatan "… (dari <nama perangkat>)".
  - Catatan yang sedang dibuka tidak ditimpa; perubahan dari perangkat lain masuk setelah catatan ditutup.
- WInote hanya memakai folder data tersembunyi khusus WInote di Drive (izin `drive.appdata`); berkas Drive lain
  tidak bisa dibuka. Isi catatan hanya diunggah ulang bila memang berubah.

### Menyiapkan sinkron Google Drive (sekali, di Google Cloud Console)

1. console.cloud.google.com → **New Project** "WInote".
2. **APIs & Services → Library** → Google Drive API → **Enable**.
3. **Google Auth Platform** → Get started: nama `WInote`, Audience **External**.
4. **Data Access** → tambah izin `.../auth/drive.appdata`.
5. **Audience** → **Publish app**.
6. **Clients → Create client → Android**: paket `id.hananote.app`, SHA-1
   `16:82:53:EA:94:60:24:38:A3:DD:07:4D:70:8B:38:7F:88:37:6C:EC` (sertifikat APK rilis).

## Perubahan 0.1.146: Pegangan garis tabel ikut saat tabel digeser

- Tabel yang dipilih lalu dipindah atau diubah ukurannya: pegangan garis kecil di atas kolom dan di kiri baris kini
  langsung ikut bergerak bersama tabel, tidak tertinggal di tempat lama sampai jari diangkat.

## Perubahan 0.1.145: Dua jari menggeser halaman di mode apa pun

- Di mode **Pilih**, dua jari sekarang menggeser dan memperbesar/memperkecil halaman seperti di mode lain.
  Sebelumnya, bila jari pertama mendarat di atas tulisan atau objek, sentuhan itu terkunci untuk memilih/memindah
  sehingga jari kedua diabaikan.
  - Begitu jari kedua mendarat, laso atau pindahan yang baru dimulai dibatalkan dan pilihan kembali seperti semula,
    lalu halaman digeser/diperbesar.
  - Pena yang sedang memilih tidak terganggu sentuhan jari (telapak tangan tetap diabaikan).
- Hal yang sama saat menggeser garis tabel dengan jari: jari kedua mengembalikan garisnya, lalu halaman digeser.

## Perubahan 0.1.144: Lebih nyaman di layar HP

Dicek di layar seukuran HP (1080 × 2400, 420 dpi), lalu yang kurang diperbaiki:

- **Catatan, dok alat bawah**: dari 13 alat sempit (±30 dp) menjadi 7 tombol selebar jari: alat tulis (Pena,
  Pensil, Kuas, Qalam, Cat air, Spidol, Selotip; ketuk lagi untuk memilih), Stabilo, Penghapus, Bentuk, Pilih,
  Teks, serta warna & ketebalan.
- **Catatan, kelompok fitur**: di HP tegak, judul kelompok tersusun 3 × 2 dan tombolnya berlipat ke baris berikut,
  jadi Halaman, PDF, Tabel, Tanggal, dan Mind map tidak lagi tersembunyi di luar layar. Di HP mendatar tetap satu
  baris.
- **Catatan, bilah atas**: Daftar isi dan Mode baca pindah ke menu ⋮ di HP, jadi judul catatan tidak terpotong.
- **Tabel di layar kecil**: bidang pegang garis tabel dibatasi seperempat lebar/tinggi sel, jadi menyeret di tengah
  sel memilih sel, bukan menggeser garis.
- **Gambar, HP tegak**: Kuas, Baur, Penghapus, Layer, dan Warna pindah ke bilah bawah (sebelumnya terpotong di
  kanan layar). Galeri dan layar Kanvas baru tersusun dua baris, jadi tombol Buat terlihat.
- **Gambar, HP mendatar**: penggeser ukuran dan opasitas dipendekkan supaya tidak menabrak bilah atas; panel tidak
  melewati tepi bawah layar.
- Tulisan "tablet" di layar Cadangan, laporan galat, presentasi, dan gambar diganti "perangkat ini".

## Perubahan 0.1.143: Tombol panah keyboard dan Garis & warna untuk sel terpilih

- **Tombol panah keyboard fisik menggerakkan kursor** saat mengetik (teks, stiker, sel tabel, ide mind map), tidak
  lagi memindahkan sorotan ke tombol-tombol di layar:
  - Kiri/kanan per huruf, atas/bawah per baris (letak mendatarnya dipertahankan), **Home/End** ke awal/akhir baris.
  - **Shift** + panah memperluas blok, **Ctrl** + kiri/kanan per kata, Ctrl + Home/End ke awal/akhir teks.
  - Di tepi sel tabel, panah pindah ke sel di sebelahnya seperti di Word (kanan/bawah: kursor di awal sel; kiri/atas:
    di akhir sel).
  - Di kolom teks lain (judul, pencarian, dialog) panah juga menggerakkan kursor.
- Saat beberapa sel dipilih, bilah atas juga berisi **Garis & warna** (garis, tebal garis, dan warna seluruh tabel).
- Bilah melayang untuk sel tabel (di mode Pensil/Pilih) diletakkan di atas tabel, atau di bawah sel bila tidak
  muat, jadi tidak lagi menutupi baris lain dan pegangan kolom.

## Perubahan 0.1.142: Pilih kolom, baris, dan beberapa sel dengan jari

- Saat mengetik di sel tabel, muncul **pegangan** kecil di atas tiap kolom, di kiri tiap baris, dan di sudut kiri
  atas tabel:
  - Ketuk pegangan kolom untuk memilih **seluruh kolom**, pegangan baris untuk **seluruh baris**, sudut kiri atas
    untuk **seluruh tabel**. Seret jari di sepanjang pegangan untuk memilih beberapa kolom atau baris sekaligus.
- **Seret jari (atau pena) melewati sel-sel** untuk memilih kotak sel, seperti di Word: mulai dari sel mana pun di
  tabel itu, termasuk dari sel yang sedang diketik (begitu jari keluar dari selnya, yang terpilih jadi sel-selnya).
  Pilihan otomatis meluas bila memotong sel gabungan.
- Selama beberapa sel dipilih, bilah atas berisi: **Gabung sel**, **Warna sel** (warna tabel atau warna sendiri),
  **Kosongkan** (hapus isinya), **Hapus baris**, **Hapus kolom** (tabel memendek/menyempit, kolom lain tetap
  lebarnya), dan ✕ untuk batal memilih.
- Ketuk sel mana pun atau mulai mengetik untuk selesai memilih. Menggeser halaman saat mengetik di tabel tetap bisa
  dengan dua jari atau dari luar tabel. Semua langkah bisa diurungkan.

## Perubahan 0.1.141: Gabung dan pisah sel tabel

- Saat mengetik di sel tabel, ketuk **Gabung & pisah** di bilah atas:
  - **Gabung kanan / Gabung bawah**: sel digabung dengan sel di sebelahnya (ketuk lagi untuk menggabung lebih
    banyak). **Gabung sebaris / Gabung sekolom**: selebar satu baris atau setinggi satu kolom penuh, cocok untuk judul.
  - Isi sel-sel yang digabung disatukan di sel gabungan, seperti di Word.
  - **Pisah sel…**: pilih jadi berapa kolom dan baris. Sel biasa dibelah dengan garis baru (kolom dibagi rata, baris
    baru setinggi barisnya sehingga tabel memanjang); sel lain di kolom/baris itu tetap utuh.
  - **Lepas gabungan**: sel gabungan kembali jadi sel-sel semula.
- Sel gabungan ikut garis, warna, baris judul, pindah sel (‹ ›), tambah baris, dan tetap tersimpan. Semua langkah bisa
  diurungkan.
- Catatan yang dibuka di WInote versi lama tetap aman: tabelnya tampil tanpa sel gabungan.

## Perubahan 0.1.140: Tombol Pilih yang selalu ada

- **Pilih** (penunjuk untuk memilih benda) sekarang punya tombol sendiri tepat setelah Pensil | Teks, dan selalu
  ada di tempat yang sama: di mode tulis maupun mode Teks, di bilah ringkas maupun bilah lengkap.
- Sekali ketuk langsung ke mode pilih (ketuk benda atau lingkari dengan laso); ketuk lagi untuk kembali ke alat atau
  mode sebelumnya (pena, bentuk, selotip, atau mode Teks). Ketikan yang sedang berjalan disimpan dulu sebelum pindah.
- Pilih tidak lagi ada di daftar pilihan kuas.

## Perubahan 0.1.139: Bilah alat ringkas (pilihan kuas)

- Deretan alat tulis di bilah tablet sekarang ringkas: **satu tombol pilihan kuas** (gambar dan nama alat yang
  sedang dipakai) dan **satu tombol pengaturan** (warna dan ketebalan, atau cara menghapus, bentuk, tipe selotip).
- Ketuk tombolnya: pilihan muncul **tegak ke bawah**. Pilihan kuas berisi Pena, Pensil, Kuas, Qalam, Cat air,
  Spidol, Stabilo, Penghapus, lalu Bentuk, Selotip, dan Pilih. Pengaturan penghapus berisi Kuas halus / Sebagian /
  Goresan utuh, Termasuk gambar, kekuatan kuas, dan ketebalan.
- Tombol panah kecil di sebelah kiri tombol kuas menjajarkan lagi semua alat, warna, dan ketebalan di bilah seperti
  dulu (dan sebaliknya). Pilihan ini diingat.

## Perubahan 0.1.138: Garis dan warna tabel ala Word

- Pilih tabel, lalu **Garis & warna** (atau dari bilah ketik saat mengisi sel):
  - **Garis yang tampil** seperti menu Batas di Word: Semua garis, Garis luar saja, Garis dalam saja, Tanpa garis,
    atau nyalakan/matikan satu per satu (Atas, Bawah, Kiri, Kanan, Dalam mendatar, Dalam tegak).
  - **Tebal garis**: Bawaan, ½, ¾, 1, 1½, 2¼, 3, 4½, atau 6 pt.
  - **Warna garis**, **warna isi sel**, dan **warna baris judul** (pilihan warna muda ala Word, warna tegas, atau
    warna sendiri). Baris judul bisa dinyalakan atau dimatikan.
  - **Baris selang-seling**: baris isi berganti warna supaya tabel panjang mudah dibaca.
  - Pratinjau di dalam jendela langsung mengikuti pilihan.
- **Warna satu sel, satu baris, atau satu kolom**: saat mengetik di sel, ketuk **Warna sel**, pilih Sel ini / Baris /
  Kolom / Semua sel, lalu warnanya. Baris baru ikut warna baris di atasnya.
- Huruf di sel berwarna gelap otomatis jadi putih supaya tetap terbaca.
- Garis yang dimatikan tetap tampil **putus-putus samar** saat menyunting (seperti "Lihat Garis Kisi" di Word) supaya
  sel mudah ditemukan; garis itu tidak tampil di mode baca, ekspor, atau cetak.
- Catatan yang dibuka di WInote versi lama tetap aman: tabelnya tampil dengan garis dan warna bawaan.

## Perubahan 0.1.137: Fitur catatan ala Goodnotes

- **Bentuk otomatis**: gambar lingkaran, kotak, segitiga, garis, atau panah seperti biasa, lalu **tahan pena sebentar**
  di ujung goresan: goresan langsung jadi bentuk yang rapi (garis masih bisa diarahkan selama pena ditahan). Bisa
  dimatikan di Alat → Bentuk otomatis.
- **Cari di dalam catatan** (ikon kaca pembesar di atas): kata dicari di teks ketik, stiker, tabel, mind map, link,
  tulisan tangan yang sudah terbaca, dan teks asli PDF di semua halaman. Hasilnya disorot kuning, bisa dituju satu per
  satu (panah atas/bawah) atau dipilih dari daftar hasil.
- **Daftar isi** (ikon daftar di atas): halaman bisa dijadikan bab atau sub-bab dengan judul sendiri (judulnya diusulkan
  dari isi halaman), diubah namanya, atau dihapus. PDF yang punya daftar isi bawaan langsung tampil di bagian "Daftar
  isi bawaan PDF". Ketuk bab untuk melompat ke halamannya. Halaman juga bisa dimasukkan dari menu gambar kecil halaman.
- **Link ke halaman atau catatan lain**: Sisipkan → Link sekarang punya tiga pilihan: Website, Halaman (di catatan ini),
  atau Catatan lain (bisa langsung ke halaman tertentu). Ketuk link lalu Buka untuk melompat.
- **Kartu hafalan** (Alat → Kartu hafalan): tiap **selotip hafalan otomatis jadi kartu**: depannya potongan halaman
  dengan selotip tertutup, belakangnya terbuka. Bisa juga menulis kartu tanya-jawab sendiri. Saat belajar, jawab dulu
  dalam hati, ketuk Tampilkan jawaban, lalu pilih Lupa, Ragu, atau Ingat: kartu yang sudah hafal diulang makin jarang
  (1, 3, 7, 14, lalu 30 hari), yang lupa diulang lagi di sesi yang sama.
- **Mode presentasi + laser** (Alat → Presentasi): bila tablet tersambung ke proyektor atau monitor (kabel USB-C ke
  HDMI atau layar nirkabel), layar itu hanya menampilkan halaman yang sedang dibuka, tanpa tombol, dan ikut berganti
  saat halaman dipindah atau ditulisi. Laser merah (pena atau satu jari) tampil di tablet dan di layar presentasi, lalu
  hilang sendiri; tidak tersimpan di catatan. Dua jari tetap menggeser halaman. Tanpa layar lain, halaman tampil layar
  penuh di tablet. Laser juga bisa dipakai sendiri (Alat → Laser).
- **Pindai dokumen dengan kamera**: Sisipkan → Pindai (menambah halaman ke catatan yang sedang dibuka) atau Catatan
  baru → Pindai dokumen dengan kamera (jadi catatan baru). Tepi kertas dikenali otomatis, bisa dipotong, diluruskan,
  dan diberi filter; hasilnya jadi halaman PDF yang bisa ditulisi. Pemindai memakai Layanan Google Play (unduhan
  pertama perlu internet).
- **Folder bertingkat**: buku bisa berisi **sub-buku** (Pilihan buku → Sub-buku baru, atau tombol +), dan sub-buku
  bisa berisi sub-buku lagi. Jalur folder tampil di atas (Rak › Kuliah › Semester 3), dan buku bisa dipindahkan ke
  buku lain (Pilihan buku → Pindahkan buku ke…). Menghapus buku ikut memindahkan sub-bukunya ke Sampah, dan
  memulihkannya mengembalikan semuanya.

## Perubahan 0.1.136: Bilah fitur turun ke bawah, bentuk pindah ke alat Bentuk

- **Bilah fitur di atas**: baris atas hanya berisi judul kelompok (Sisipkan, Suara, Tulisan, Alat, Halaman, PDF).
  Diketuk: tombol-tombol kelompok itu **turun** di baris bawahnya. Diketuk lagi: barisnya **naik** dan tersembunyi.
  Ketuk kelompok lain untuk langsung berganti isi. Tidak lagi melebar ke samping, jadi kelompok lain tidak terdorong
  keluar layar (terutama saat tablet berdiri). Kelompok terakhir yang dibuka diingat.
- **Selotip**: tombol Bentuk dihapus; selotip hanya Lurus dan Bebas. Selotip berbentuk yang sudah ada di catatan tetap
  tampil dan bisa dibuka/ditutup seperti biasa.
- **Alat Bentuk** (ikon segitiga di deretan pena) sekarang punya Kotak tumpul, Belah ketupat, Segi enam, Bintang, dan
  Hati, selain Garis, Panah, Kotak, Lingkaran, dan Segitiga.

## Perubahan 0.1.163: Gaya kaca ringan

- Tampilan baru bergaya kaca (ala Liquid Glass): latar gradasi lembut biru–ungu–peach, bilah dan panel setengah
  bening dengan tepi berkilau, sudut tetap bulat. Berlaku di rak, layar tulis, Mode baca, terang maupun gelap.
- **Sangat ringan:** tidak memakai blur sungguhan. Gradasi digambar sekali lalu dipakai ulang, dan panel hanya
  warna setengah bening, jadi pena tidak ikut melambat.
- **Transparansi bisa diatur 0–60%:** rak → ikon palet (Tampilan aplikasi) → Gaya tampilan **Kaca** → geser
  **Transparansi kaca**. 0% = panel padat, paling mudah dibaca. Bawaan 30%.
- **Tampilan lama** di dialog yang sama mengembalikan gaya sebelumnya persis.
- Letak tombol belum diubah, jadi tidak ada fitur yang pindah atau hilang.

## Perubahan 0.1.164: Rekam video presentasi

- Di **Putar slide** dan **presentasi mind map**, tombol rekam merah ada di bilah atas (ketuk bagian atas layar bila
  bilahnya tersembunyi). Presentasi lalu dijalankan seperti biasa: perpindahan slide, animasi, gerak kamera mind map,
  laser, dan video/suara kartu terekam persis saat presenter menjalankannya.
- Yang direkam hanya isi presentasi. Menu, tombol, petunjuk, dan notifikasi tidak ikut. Tidak perlu izin rekam layar.
- Suara dari mikrofon ikut terekam (izin diminta sekali); bila izin ditolak, video tetap dibuat tanpa suara.
- Selama merekam ada tanda kecil di pojok kanan bawah (hanya di layar): waktu, **Jeda/Lanjut**, dan **Berhenti**.
  Aplikasi ditinggalkan → rekaman otomatis dijeda.
- Berhenti, atau keluar dari presentasi, menyimpan video MP4 di **Galeri › Movies/WInote**, lalu muncul **Bagikan**.
- Ringan: gambar video hanya diperbarui saat layar presentasi berubah (saat diam sekali per detik). Resolusi mengikuti
  bentuk layar, sampai setara 1080p.

## Perubahan 0.1.165: Excel, Google Sheets, CSV, dan rumus ala Excel

- **Rumus tabel jauh lebih lengkap** (nama Excel; sebagian juga nama Indonesia seperti JIKA, JUMLAH.JIKA):
  - jumlah dan statistik: SUM, AVERAGE, MIN, MAX, COUNT, COUNTA, COUNTBLANK, PRODUCT, MEDIAN, SUMPRODUCT
  - bersyarat: SUMIF, COUNTIF, AVERAGEIF, SUMIFS, COUNTIFS, AVERAGEIFS, MAXIFS, MINIFS (syarat ">100", "<>Lunas",
    "Ja*")
  - logika: IF, IFS, IFERROR, IFNA, AND, OR, NOT, ISBLANK, ISNUMBER, ISTEXT, ISERROR
  - pencarian: VLOOKUP, HLOOKUP, XLOOKUP, INDEX, MATCH, CHOOSE
  - angka: ROUND, ROUNDUP, ROUNDDOWN, INT, TRUNC, MOD, ABS, POWER, SQRT, CEILING, FLOOR
  - teks: CONCAT, TEXTJOIN, LEFT, RIGHT, MID, LEN, UPPER, LOWER, PROPER, TRIM, SUBSTITUTE, REPT, VALUE, TEXT
  - tanggal: TODAY, DATE, YEAR, MONTH, DAY, WEEKDAY, DAYS, DATEDIF, EDATE, EOMONTH, NETWORKDAYS
  - pembanding = <> < <= > >=, penggabung teks &, teks "dalam kutip", kolom utuh A:A, BENAR/SALAH.
  - Tanggal "07/12/2026" dikenali sebagai tanggal (bisa dihitung selisihnya).
- **Buka Excel (.xlsx) dan CSV**: Catatan baru → **Buka Excel / Google Sheets / CSV…**, atau "Buka dengan/Bagikan ke
  WInote" dari aplikasi lain. Satu halaman per sheet, berisi satu tabel utuh yang bisa diedit; rumus Excel tetap
  dihitung, angka ditulis cara Indonesia mengikuti formatnya (Rp, %, desimal, tanggal), warna isi, baris judul,
  sel gabungan, lebar kolom, dan tinggi baris ikut. Paling banyak 500 baris × 50 kolom per sheet.
- **Google Sheets**: di aplikasi Google Sheets pilih *Bagikan & ekspor → Kirim salinan → Excel (.xlsx)* ke WInote.
- Rumus yang memakai sheet lain atau fungsi yang belum dikenal dipakai hasil terakhirnya saja (angka tetap).
  Berkas .xls lama: simpan ulang sebagai .xlsx dulu.
- **Simpan ke Excel**: Ekspor → **Excel (.xlsx)**: tiap tabel jadi satu sheet (nama sheet asli untuk catatan dari
  Excel), rumus tetap rumus Excel, angka tetap angka dengan formatnya. Catatan dari Excel memakai format ini secara
  bawaan.

## Perubahan 0.1.166: Bilah mengetik di atas layar

- Bilah alat saat mengetik di sel tabel, teks, dan mind map (‹ ›, + Baris, Gabung & pisah, Warna sel, Rumus, huruf,
  dan lainnya) sekarang selalu muncul di bagian atas layar, di bawah bilah aplikasi, tidak lagi menempel di dekat
  kursor yang sering menutupi tulisan. Bila yang diketik tepat di bawah tempat itu (baris paling atas), bilah pindah
  ke bawahnya. Berlaku di tablet dan HP.

## Perubahan 0.1.167: Rumus antarhalaman dan mengetik rumus ala WPS

- **Rumus memakai tabel di halaman lain** (seperti antar-sheet di WPS/Excel): `=Hal1!D2*2`,
  `=SUM('Stok Gudang'!C2:C20)`, `=VLOOKUP("Daun";Harga!A:C;3;FALSE)`. Catatan dari Excel memakai nama sheet
  aslinya; catatan biasa memakai Hal1, Hal2, … (nomor halaman). Yang dipakai tabel paling atas di halaman itu.
  Hasilnya ikut berubah bila tabel di halaman itu diubah, dan tetap jadi rumus antar-sheet saat disimpan ke Excel
  (dan sebaliknya, rumus antar-sheet dari Excel tetap hidup).
- **Mengetik rumus ala WPS** (ketik `=` di sel tabel):
  - ketuk sel untuk memasukkan alamatnya; ketuk sel lain untuk menggantinya; seret beberapa sel untuk rentang;
  - alamat di rumus berwarna, dan sel yang dipakai diberi kotak warna yang sama di tabel;
  - saran nama fungsi saat mengetik huruf (juga nama Indonesia: JIKA → IF), petunjuk isian di dalam kurung dengan
    isian yang sedang diketik ditebalkan;
  - **fx**: daftar semua fungsi per golongan dengan pencarian;
  - tombol tanda `( ) ; : + − × ÷ = < > & " % $`;
  - **Sel di halaman lain**: pilih halaman, lalu ketuk sel, rentang (Rentang menyala), atau huruf kolom;
  - hasil rumus langsung tampil di bilah (dengan penjelasan bila salah).
  - Bilah rumus selalu di atas; sel yang diketik digeser ke bawah bilah bila tertutup.
- Perbaikan: sel yang sedang diketik tetap menampilkan rumusnya saat halaman digeser.

## Perubahan 0.1.168: Tulisan tangan Arab jadi teks dan bisa dicari

- **Bahasa tulisan baru** (grup **Tulisan** → **Bahasa**, atau menu ⋮ → **Bahasa tulisan**):
  - **Otomatis + Arab**: tulisan Indonesia dan Inggris tetap dibaca seperti biasa, dan baris yang ditulis dari kanan
    ke kiri dikenali sebagai huruf Arab lalu dibaca dengan kamus Arab.
  - **Bahasa Arab**: semua tulisan dibaca sebagai huruf Arab.
  Pengenalnya ML Kit Digital Ink Recognition (mesin yang sama dengan Gboard). Kamus Arab sekitar 20 MB, diunduh
  sekali saat bahasa ini dipilih (perlu internet), setelah itu bekerja tanpa internet.
- **Alurnya sama seperti tulisan Latin**: tulis dengan pena, lingkari dengan laso, ketuk **Jadi teks**. Teks Arab
  hasilnya dirata kanan, ujung kanannya tepat di tempat tulisan tangannya dimulai, dan duduk di garis tulisannya.
  Teks otomatis juga bisa dipakai; kata Arab berikutnya menyambung ke kiri teks Arab di baris yang sama.
- **Cari di catatan** dan pencarian di pustaka menemukan tulisan tangan Arab yang masih berupa coretan, dan teks Arab
  ketik. Pencarian tidak membedakan harakat, tatwil, bentuk alif (أ إ آ ٱ), ta marbutah dan ha (ة/ه), alif maqsurah
  dan ya (ى/ي), hamzah di atas wau/ya, serta angka Arab (٣) dan angka biasa (3). Kotak sorotan di tulisan tangan Arab
  dihitung dari kanan.
- Saat pembacaan huruf Arab dinyalakan, tulisan tangan di catatan lama dibaca ulang di latar (saat membuka Cari),
  supaya tulisan Arab lama yang dulu terbaca sebagai huruf Latin ikut bisa dicari.

## Perubahan 0.1.169: Buka, edit, dan simpan PowerPoint; bentuk ala PowerPoint

Mengacu ke fitur DeckCraft (storytold/deckcraft, sumber terbuka MIT/Apache), ditulis ulang untuk WInote.

- **Buka PowerPoint / Google Slides (.pptx)**: rak → Catatan baru → **Buka PowerPoint / Google Slides…**, atau "Buka
  dengan WInote" dari WhatsApp/pengelola berkas. Satu halaman per slide, seukuran slide.
  - Teks bisa diedit, lengkap dengan ukuran, warna, font, tebal/miring/garis bawah/coret, perataan, butir, dan
    penomoran. Gaya diwariskan dari master dan tata letak seperti di PowerPoint.
  - Bentuk: 187 bentuk bawaan PowerPoint (definisi standar ECMA-376) dan bentuk bebas, dengan isi warna/gradasi,
    garis, putus-putus, dan ujung panah. Teks di dalam bentuk dikelompokkan dengan bentuknya.
  - Gambar (dengan potongan, putaran, balik), tabel (sel gabungan, warna gaya tabel), grafik kolom/batang/garis/
    area/pai/donat (digambar dari angkanya), SmartArt, kelompok, latar warna/gradasi/gambar, dan hiasan master
    (dikunci di lapisan bawah).
  - Transisi slide dan animasi masuk (muncul, memudar, terbang dari empat arah, usap, zoom, putar) ikut ke **Putar
    slide**, langkah per ketukan.
  - Belum: .ppt lama (simpan dulu sebagai .pptx), video, efek keluar/penekanan, teks miring/tegak di bentuk yang
    diputar (teksnya tampil mendatar).
- **Simpan ke PowerPoint**: Ekspor → **PowerPoint (.pptx)** (bawaan untuk catatan dari PowerPoint). Teks, gambar,
  bentuk, tabel, latar, transisi, dan animasi masuk tetap bisa diedit di PowerPoint/Google Slides/WPS; tulisan
  tangan dan stiker ikut sebagai gambar di atas slide.
- **Sisipkan → Bentuk**: 48 bentuk pilihan (kotak, kotak tumpul, lingkaran, panah, chevron, bintang, awan, balon
  kata, diagram alur, tabung, kubus, garis berpanah, …). Saat bentuk dipilih, bilahnya berisi **Isi** (warna atau
  tanpa isi), **Garis** (warna, tebal, tanpa garis, panah untuk garis), dan **Teks** (menulis di dalam bentuk).
- Definisi bentuk preset diambil dari Apache POI (`presetShapeDefinitions.xml`, Apache License 2.0), disimpan
  di `app/src/main/assets/geom/preset-shapes.xml`.

## Perubahan 0.1.170: Stiker gambar ikut sinkron Google Drive

- Stiker gambar di menu **Sisipkan → Stiker** sekarang ikut sinkron dengan akun Google Drive yang sama, seperti
  catatan, sampul, dan font. Stiker yang ditambah di tablet muncul di HP (dan sebaliknya); stiker yang dihapus
  dari menu di satu perangkat ikut hilang di perangkat lain. Menambah atau menghapus stiker memicu sinkron
  beberapa detik kemudian.
- Di awan, tiap stiker tersimpan sebagai `k-<nama berkas>` di folder data aplikasi WInote.

## Perubahan 0.1.171: Pesan "Video tersimpan" ringkas di HP

- Sesudah merekam video presentasi, pesannya kini satu kapsul kecil di pojok bawah: ikon centang, "Video
  tersimpan" dan di bawahnya "Galeri › Movies/WInote" dengan huruf kecil, tombol **Bagikan** berikon, dan tombol
  tutup. Lebarnya paling besar 380 dp; teks panjang dipotong, tombolnya tidak pernah terjepit (dulu di HP tulisan
  "Bagikan" turun per huruf dan pesannya memakan sepertiga layar). Toast ganda dihapus.

## Perubahan 0.1.172: Garis sel, rumus Word, kunci catatan, catatan cepat, tenggat, rekam rapat

- **Garis untuk sel terpilih saja.** Pilih beberapa sel (atau ketik di satu sel), lalu **Garis & warna**: di atas
  dialognya ada pilihan "n sel terpilih" atau "Seluruh tabel". Untuk sel terpilih bisa dipilih tepi luar
  (Atas/Bawah/Kiri/Kanan), garis dalam (mendatar/tegak), tebal, dan warnanya; tepi yang tidak dipilih dihilangkan.
  "Kembalikan garis sel ini ke garis tabel" menghapus pengaturan khususnya. Ikut tersimpan, tersinkron, dan terbawa
  saat diekspor ke Word dan PowerPoint.
- **Rumus tabel ke dan dari Word sebagai rumus.** Rumus di tabel WInote diekspor menjadi field rumus Word
  (`=SUM(ABOVE)`, `=B2*C2`, `=ROUND(A1,2)`, …) beserta hasilnya, jadi di Word bisa diperbarui dengan F9. Sebaliknya,
  field rumus di tabel dokumen Word (.docx dan .doc) masuk ke WInote sebagai rumus yang dihitung ulang. Rumus yang
  tidak dikenal Word (misalnya VLOOKUP), atau yang merujuk sel berisi satuan/mata uang seperti "50 kg" dan
  "Rp3.000" (Word dan LibreOffice menghitungnya 0), tetap dikirim sebagai angka hasilnya.
- **Kunci catatan.** Tahan catatan di rak › **Kunci catatan**. Catatan dibuka dengan sidik jari, wajah, atau
  PIN/pola HP (kunci layar HP sendiri; WInote tidak menyimpan sandi). Gambar kecilnya, isinya di pencarian, dan
  isinya di widget disembunyikan; pratinjau di daftar aplikasi terbaru juga ditutup (Android 13 ke atas). Terkunci
  lagi begitu ditutup atau aplikasi ditinggal lebih dari 1 menit. Status kunci ikut tersinkron. Bila HP belum memakai
  kunci layar, WInote mengarahkan ke Pengaturan.
- **Catatan cepat dari layar utama.** Tahan ikon WInote › **Catatan cepat** langsung membuka catatan baru di buku yang
  terakhir dipakai. Pintasan itu bisa diseret ke layar utama menjadi ikon sendiri.
- **Tenggat di daftar centang.** Saat mengetik, ketuk ikon jam di bilah teks: pilih tanggal (dan jam bila perlu).
  Tenggatnya ditulis di ujung baris tugas, misalnya "☐ Kirim laporan ⏰ 14 Des 2026 09.00" (baris biasa otomatis
  dijadikan kotak centang). Notifikasi muncul pada jamnya (tanpa jam: pukul 08.00) dengan tombol **Selesai** yang
  mencentang tugasnya. Ikon jam di rak membuka daftar semua tenggat yang belum selesai, yang terlewat diberi tanda.
- **Tenggat ke Google Calendar.** Di jendela tenggat nyalakan "Masukkan ke Google Calendar" dan pilih kalendernya.
  Tiap tenggat menjadi acara di kalender akun Google di HP (otomatis tersinkron ke Google Calendar): ikut berubah bila
  tanggalnya diubah, diberi ✓ bila dicentang, dan dihapus bila tenggatnya dihapus. Tugas di catatan terkunci masuk
  tanpa isi teksnya.
- **Rekam rapat.** Suara › **Rekam rapat** merekam tanpa jendela yang menghalangi; bilah kecil di pojok kanan atas
  menunjukkan waktunya (Jeda/Selesai). Tiap tulisan tangan yang ditulis selama merekam mencatat detik rekamannya.
  Sesudah selesai, rekamannya ditempel di halaman. Saat diputar, tulisan yang ditulis pada detik itu disorot, dan
  mengetuk tulisan (dengan pena atau jari) melompat ke saat tulisan itu ditulis. Bisa juga: pilih tulisan ›
  **Dengar saat ditulis**.
  Yang tersambung baru tulisan tangan; teks yang diketik selama merekam belum.
- Diuji di emulator tablet Android 13. Belum diuji di HP/tablet asli: sidik jari/wajah sungguhan, notifikasi saat HP
  tidur lama, dan sinkron Google Calendar dengan akun Google asli.

## Perubahan 0.1.173: Latar rak dan latar buku, kunci buku, atur posisi sampul

- **Latar rak.** Tampilan (ikon palet) › **Ganti latar rak…**: gradasi siap pakai (Fajar, Laut, Daun, Lavender, Senja,
  Pasir, Kabut, Persik), warna lembut, atau gambar dari galeri. Gambar diatur posisinya dulu (geser, cubit/penggeser
  untuk memperbesar) dan bisa diredupkan supaya tulisan tetap terbaca. Di tema gelap, warna dan gradasi otomatis
  diredupkan.
- **Latar isi buku.** Di dalam buku: ⋮ › **Latar isi buku…**. Tiap buku boleh punya latar sendiri; "Ikut rak" memakai
  latar rak. Sub-buku tanpa latar sendiri memakai latar buku induknya. Latar buku dan gambarnya ikut sinkron Google
  Drive; latar rak disimpan per perangkat.
- **Kunci buku.** Tahan buku di rak (atau ⋮ di dalam buku) › **Kunci buku**. Buku dibuka dengan sidik jari, wajah,
  atau PIN HP; isi dan sub-bukunya ikut terkunci, termasuk saat catatannya dibuka dari widget, pencarian, atau
  pengingat tenggat. Sampulnya tetap tampil dengan tanda gembok. Terkunci lagi begitu buku ditinggalkan atau
  aplikasi ditinggal lebih dari 1 menit.
- **Atur posisi sampul.** Sesudah memilih gambar sampul, muncul jendela **Atur posisi sampul**: geser gambar dan
  cubit (atau pakai penggeser **Perbesar**) sampai bagian yang diinginkan ada di dalam bingkai, lalu **Pakai**.
- Diuji di emulator tablet Android 13 (latar gradasi dan gambar, atur posisi sampul dan latar, kunci buku dengan
  PIN). Belum diuji di HP/tablet asli.

## Perbaikan 0.1.174: Buka kunci buku/catatan, font yang dihapus

- **Buku atau catatan terkunci tidak terbuka sesudah sidik jari/PIN berhasil** (di 0.1.173 layar kunci tetap tampil).
  Penyebabnya: layar tidak diberi tahu bahwa kuncinya sudah dibuka. Sekarang layar langsung berganti ke isi buku atau
  catatannya.
- **Font yang dihapus muncul lagi.** Sinkron Google Drive mengunduh kembali font yang sudah dihapus di perangkat ini.
  Sekarang font yang dihapus ikut dihapus di Google Drive dan di perangkat lain, seperti stiker. Font yang terlanjur
  kembali sebelum versi ini perlu dihapus sekali lagi.

## Perbaikan 0.1.175: Jendela tenggat tertutup sendiri

- Saat mengatur tenggat (memilih kalender Google, mengetik jam), jendelanya tertutup sendiri. Penyebabnya: keyboard
  turun ketika daftar kalender dibuka, dan WInote menganggap ketikan sudah selesai. Sekarang selama jendela tenggat
  terbuka, ketikan tidak diakhiri; keyboard muncul lagi sesudah jendela ditutup.
- Daftar kalender menampilkan nama kalender dan akunnya di dua baris.
- Di tablet mendatar, jendela tenggat dibagi dua: kalender di kiri, jam dan Google Calendar di kanan, jadi semuanya
  terlihat tanpa menggulir. Di HP tetap satu kolom.

## Perubahan 0.1.176: Pindai teks huruf Latin dan Arab

- **Sisipkan › Pindai teks** (HP: menu Sisipkan › Pindai teks). Pilih jenis huruf: **Huruf Latin**, **Huruf Arab**, atau
  **Arab + Latin**, lalu ambil gambar dari **Kamera** (pemindai dokumen: tepi kertas dikenali dan diluruskan, bisa
  beberapa halaman), **Foto dari galeri** (sampai 10 foto), atau **Gambar terpilih** di halaman. Gambar di halaman juga
  bisa langsung dibaca: pilih gambarnya › **Ambil teks**.
- Hasilnya tampil dulu dan bisa diperbaiki, lalu **Salin** atau **Sisipkan ke halaman** sebagai teks ketik (teks Arab
  otomatis rata kanan). Pilihan **Gabung baris jadi paragraf** diingat.
- Semua dibaca di perangkat; gambar tidak dikirim ke mana pun. Huruf Latin memakai ML Kit (ikut di aplikasi). Huruf
  Arab memakai Tesseract dengan kamus `tessdata_best` (±12 MB, ditambah ±6 MB untuk Arab + Latin) yang diunduh sekali
  saat pertama dipakai.
- Untuk huruf Arab, WInote mencari letak baris sendiri lalu membaca tiap baris di beberapa ukuran, karena pencari baris
  Tesseract sering melewatkan baris Arab.
- Batasan: harakat belum tentu terbaca; tulisan tangan Arab dan halaman dua kolom belum didukung (potong per kolom
  di pemindai). Diuji di emulator dengan gambar teks cetak; belum diuji dengan foto kitab sungguhan.

## Perubahan 0.1.177: Pindai ayat Al-Qur'an

- Pindai teks punya pilihan baru **Ayat Al-Qur'an**. Hasil bacaan gambar mushaf dicocokkan dengan teks Al-Qur'an,
  lalu yang tampil (dan disisipkan) adalah ayat yang persis dalam rasm Utsmani, **lengkap dengan harakat**, tanda
  waqaf, nomor ayat ﴿٢٥٥﴾, dan nama surat, misalnya *(QS. Al-Baqarah [2]: 255)*. Bacaan Tesseract yang belum
  sempurna (huruf salah, kata tergabung, baris terlewat) tetap dikenali ayatnya. Beberapa ayat, beberapa surat, atau
  beberapa foto sekaligus juga bisa; basmalah di awal surat ditaruh di baris sendiri.
- Pilihan **Pakai teks mushaf** bisa dimatikan untuk melihat bacaan aslinya. Bila ayatnya tidak dikenali, yang tampil
  bacaan apa adanya dengan keterangan.
- Teks Al-Qur'an dari **Tanzil Project** ([tanzil.net](https://tanzil.net), CC BY 3.0), disertakan apa adanya
  (Uthmani dan Simple Clean, dengan catatan hak ciptanya) di `assets/quran/`, jadi pencocokan tidak butuh internet.
- Pembacaan huruf Arab diperbaiki untuk semua pilihan: jarak antarbaris dicari dari pola tinta halaman, jadi harakat
  dan tanda waqaf di sela baris tidak lagi membuat baris tergabung atau terpotong; tiap baris diperbesar sampai
  ukuran yang pas (gambar kecil seperti tangkapan layar 750 piksel ikut diperbesar); baris harakat yang terbaca
  terpisah dibuang.
- Diuji di emulator dengan gambar Ayat Kursi dari Mas Wildan (750×750, mushaf Utsmani berharakat): bacaan mentahnya
  masih banyak salah, tetapi ayatnya dikenali sebagai Al-Baqarah 255 dan teks mushafnya tersisip utuh. Teks Arab
  biasa tetap terbaca 3/3 baris. Belum diuji dengan foto mushaf dari kamera HP.

## Perubahan 0.1.178: Pindai halaman campuran Arab + Latin

- Foto yang berisi tulisan Arab dan terjemahan Indonesia (mis. kutipan bertulisan tangan) sekarang terbaca: tiap baris
  dikenali sendiri. Baris berhuruf Latin dibaca ML Kit (bersih), baris Arab dibaca Tesseract. Dulu semua baris dibaca
  dengan kamus Arab sehingga baris Latin jadi huruf Arab acak.
- Baris pendek seperti judul ("قرأتُ اقباس يقول") tidak lagi terlewat.
- **Arab + Latin** tidak lagi mengunduh kamus Indonesia tambahan (±6 MB lebih hemat).
- Diuji di emulator dengan foto kutipan dari Mas Wildan: 8 baris Latin terbaca benar, 7 baris Arab terbaca dengan
  sebagian huruf salah (tulisan tangan Arab memang sulit bagi Tesseract). Belum diuji di HP asli.

## Perubahan 0.1.179: Salin dan tempel antar aplikasi

- Dulu **Salin/Potong/Tempel** di halaman hanya memakai papan klip di dalam WInote, jadi tidak bisa ditempel di
  aplikasi lain, dan salinan dari aplikasi lain tidak bisa ditempel di WInote. Sekarang keduanya memakai papan klip
  Android juga.
- **WInote → aplikasi lain**: kotak teks yang disalin jadi **teks biasa**; tulisan tangan, gambar, bentuk, tabel, dan
  benda lain jadi **gambar PNG** (apa yang terlihat di halaman, dipotong pas). Bila yang dipilih campuran teks dan
  gambar, keduanya dibawa dan aplikasi tujuan mengambil yang cocok.
- **Aplikasi lain → WInote**: tahan di tempat kosong → **Tempel**. Teks jadi kotak teks baru di titik itu; gambar jadi
  gambar di halaman. Menu Tempel muncul juga bila yang ada hanya salinan dari aplikasi lain.
- Salinan terbaru yang menang: bila terakhir menyalin di aplikasi lain, itu yang ditempel; bila terakhir menyalin di
  WInote, yang ditempel salinan utuhnya (tetap bisa disunting, bukan gambar).
- Diuji di emulator (papan klip sistem diperiksa langsung); belum diuji dengan aplikasi lain sungguhan di HP.

## Perubahan 0.1.180: Hasil pindai dokumen: halaman baru atau disisipkan

- Sisipkan › **Pindai** (kamera) tidak lagi langsung membuat halaman baru. Setelah memindai, WInote bertanya:
  **Halaman baru** (tiap lembar jadi satu halaman, bisa ditulisi di atasnya, seperti sebelumnya),
  **Sisipkan di halaman ini** (lembar jadi gambar di halaman yang sedang terbuka, bisa digeser/diubah ukurannya), atau
  **Batal**.
- Satu lembar disisipkan seperti gambar biasa. Beberapa lembar ditumpuk ke bawah di tengah halaman dan diperkecil
  bila tidak muat.
- Pindai dari rak (membuat catatan baru) tidak berubah.
- Diuji di emulator dengan hasil pindaian tiruan (pemindai kamera Google tidak bisa dijalankan di emulator); belum
  diuji dengan kamera sungguhan.

## Perubahan 0.1.181: Objek terkunci: geser jari menggeser kertas

- Objek yang terkunci tetap bisa **dipilih** di mode Pilih (ketuk, atau tahan untuk menu), tetapi tidak bisa digeser.
  Bila **jari** menggeser di atas objek terkunci, yang bergeser **kertasnya** (objek tetap di tempat dan tetap
  terpilih), jadi tidak ada lagi pemberitahuan "Terkunci, jadi tidak bergeser" untuk jari.
- Pena yang menyeret objek terkunci tetap tidak memindahkannya dan memberi pemberitahuan seperti sebelumnya.
- Diuji di emulator: geser jari di atas gambar terkunci menggeser halaman (objek tidak berpindah, tetap terpilih),
  ketuk memilihnya lagi, dan sesudah Buka kunci seretan memindahkan gambar.


## Perubahan 0.1.182: Pindai teks disederhanakan, Google Lens untuk huruf lain

- Pindai teks tinggal dua pilihan: **Huruf Latin** (ML Kit, di HP tanpa internet) dan **Huruf lain (Google Lens)**.
- "Buka Google Lens" membuka Lens (Arab, Mandarin, Jepang, Hindi, dll.). Salin teksnya di Lens, kembali ke WInote, lalu Tempel (sejak 0.1.179 Tempel membaca papan klip sistem).
- Dibuang: mode Huruf Arab, Arab + Latin, Ayat Al-Qur'an (beserta teks Tanzil), dan OCR lewat Google dengan kunci API. Mesin Tesseract ikut dibuang, jadi APK lebih kecil.
- Tombol "Buka Google Lens": membuka Lens mandiri bila terpasang, selain itu aplikasi Google dengan petunjuk "ketuk ikon kamera (Lens)" (Google tidak menyediakan alamat resmi untuk langsung membuka kamera Lens). Versi pertama gagal di HP karena aplikasi tidak diberi izin melihat paket Google (Android 11+); diperbaiki di 0.1.184.


## Perubahan 0.1.185: Kamera langsung sisip

- **Sisipkan → Kamera** (HP: menu Sisipkan → "Kamera (foto)"): membuka kamera, setelah difoto langsung disisipkan ke halaman seperti gambar dari galeri. Izin kamera diminta sekali.
- Foto sementara disimpan di cache lalu dihapus setelah disisipkan. Dibatalkan = tidak ada yang disisipkan.
- Diuji di emulator: tombol memunculkan permintaan izin kamera, dan foto tiruan tersisip di halaman. Mengambil foto sungguhan dengan kamera HP belum dicoba.

## Perubahan 0.1.186: Perbaikan foto kamera

- Foto dari **Sisipkan → Kamera** gagal dengan "Gambar tidak bisa dibuka" karena berkas foto sementara dihapus sebelum gambarnya selesai dibaca (pembacaan jalan di latar). Kini berkas dibiarkan dan foto lama (lebih dari 1 jam) dibersihkan saat kamera dibuka lagi.
- Uji emulator kini memakai berkas di `cache/foto/` seperti jalur kamera sungguhan.

## Perubahan 0.1.187: Pilih banyak buku dan catatan

- Di rak dan di dalam buku: tahan buku atau catatan → **Pilih banyak**. Lalu ketuk yang lain untuk menambah atau mengurangi pilihan (tanda centang di pojok kartu).
- Bilah atas berubah jadi "N dipilih" dengan tombol: **Pilih semua**, **Pindahkan**, **Hapus**, dan menu ⋮ (**Sematkan/Lepas sematan**, **Kunci/Lepas kunci**; kunci hanya minta sidik jari/PIN sekali untuk semuanya).
- Hapus banyak masuk ke Sampah seperti biasa (buku beserta isinya). Memindah buku tidak bisa ke dalam dirinya sendiri. Tombol kembali atau ✕ membatalkan pilihan.
- Diuji di emulator tablet: pilih 3 catatan, hitungan benar, hapus sekaligus lalu mode pilih selesai. Pindah, sematkan, kunci, dan pilih buku belum diuji di emulator/HP asli.

## Perubahan 0.1.188: Link ke catatan lokal membuka berdampingan

- Mengetuk link ke catatan lain di dalam WInote kini langsung membuka **mode berdampingan**: catatan tujuan muncul di samping (tepat di halaman yang dituju bila link menunjuk halaman), catatan yang sedang ditulis tetap terbuka. Dulu catatan tujuan membuka layar penuh dan meninggalkan catatan asal.
- Link ke halaman di catatan yang sama tetap melompat ke halaman itu. Link ke karya gambar tetap dibuka penuh (gambar tidak bisa berdampingan).
- Bila catatan itu sudah terbuka di samping, halamannya dimuat ulang ke halaman tujuan. Diuji di emulator.

## Perubahan 0.1.189: Hapus latar untuk kaligrafi dan tulisan

- Di **Hapus latar** ada cara ketiga, **Tulisan**: hanya tinta yang dipertahankan, kertasnya hilang (termasuk di dalam huruf, sela-sela kaligrafi, dan kertas yang bayangannya tidak rata). Hasilnya PNG berwarna tinta asli dengan tepi halus tanpa pinggiran putih.
- Ada penggeser **Kepekaan tulisan**: ke kanan bila goresan tipis ikut hilang, ke kiri bila masih ada noda kertas. Ambang dasarnya dicari otomatis.
- Cocok untuk kaligrafi Arab, tulisan tangan, dan cap di atas kertas terang. Tulisan terang di atas latar gelap belum didukung.
- Diuji di emulator dengan foto kaligrafi basmalah di atas kertas krem bernoda bayangan: hasilnya tulisan hijau transparan. Pengukuran angka dibandingkan dengan aslinya hanya dilakukan di komputer (kecocokan 98%).

## Perubahan 0.1.190: Hapus latar mengenali tulisan otomatis

- Penyebab bagian putih tersisa di tengah kaligrafi: cara Otomatis dan Latar polos hanya menghapus latar yang tersambung ke tepi gambar, jadi putih yang terkurung di dalam huruf tidak ikut.
- Kini gambar yang terbaca sebagai **tulisan di atas kertas** (kertas mendominasi, tinta sedikit dan berwarna seragam) langsung memakai cara **Tulisan**, yang juga menghapus bagian dalam huruf. Ada keterangan di dialog; cara lain tetap bisa dipilih. Foto biasa tetap memakai Otomatis.
- Diuji di emulator dengan kaligrafi hitam di atas putih: terdeteksi otomatis dan hasilnya transparan penuh.

## Perubahan 0.1.191: Arah bayangan gambar dan bilah seleksi bisa dilipat

- Dialog **Bayangan gambar** punya pengatur **Arah bayangan** (0–360°, 8 tombol arah + penggeser). Bawaannya tetap jatuh ke bawah agak kanan (70°), jadi bayangan lama tidak berubah. Arah tersimpan di berkas (format versi 15; berkas lama tetap terbuka).
- **Bilah seleksi objek** mulai terlipat: hanya tombol titik tiga di pojok kanan atas area halaman; bilah penuh muncul saat diketuk (titik tiga di bilah menyembunyikannya lagi, tiap seleksi baru mulai terlipat).
- Uji emulator: `sudut-bayangan.sh`, `lipat-bilah.sh`.

## Perubahan 0.1.193: Lisensi per akun Google (mati sampai dikonfigurasi)

- Fondasi penjualan tanpa Play Store: pembeli masuk dengan akun Google; server lisensi berupa Google Sheet + Apps Script (`lisensi/Kode.gs`) memeriksa bukti login (ID token) dan mencocokkan email dengan daftar pembeli, mendaftarkan perangkat (bawaan maks. 2) dan menjawab sewa lisensi bertanda tangan RSA (30 hari). Aplikasi hanya membawa kunci publik, jadi jawaban tidak bisa dipalsukan; sewa tersimpan sehingga aplikasi jalan tanpa internet selama sewa berlaku, dengan pengingat 14 hari sebelum habis.
- **Mati secara bawaan**: selama `license_server_url`/`license_web_client_id` di `res/values/lisensi.xml` kosong (dan di APK debug), aplikasi terbuka seperti biasa. Panduan pemasangan: `lisensi/PANDUAN.md`.
- Opsi masa coba (`license_trial_days`), tombol Beli (`license_buy_url`), jam mundur terdeteksi, kode perangkat ditampilkan untuk bantuan.
- Uji: logika skrip dijalankan dengan tiruan layanan Google (node) dan tanda tangannya diperiksa kode Kotlin (`LicenseCore`): sah, perangkat lain, data diubah, tanda tangan rusak, habis, jam mundur. Layar kunci dan masa coba diuji di emulator (`lisensi-layar.sh`). **Belum diuji**: masuk Google sungguhan dan server Apps Script sungguhan (perlu klien web + deploy milik Mas Wildan).

## Perubahan 0.1.194: Lisensi dinyalakan

- `res/values/lisensi.xml` kini berisi alamat server lisensi (Apps Script milik Mas Wildan) dan ID klien web Google. APK rilis meminta lisensi (masuk Google, email harus ada di lembar "Lisensi"); APK debug tetap tanpa lisensi. Tautan beli dan masa coba masih kosong/0.

## Perubahan 0.1.195: Keluar dari lisensi
- Sinkron → tombol **Lisensi** (muncul bila lisensi/masa coba aktif): menampilkan email, masa sewa, paket, kode perangkat; tombol **Periksa lisensi** dan **Keluar dari lisensi** (dengan konfirmasi).
- Keluar: perangkat dilepas dari daftar di server (bukti = sewa bertanda tangan di perangkat), sewa lokal dihapus, layar kunci muncul lagi. Maks. beberapa kali per 30 hari (kolom I "Riwayat lepas") agar satu lisensi tidak dibagi bergiliran.
- Spanduk "Perbarui" → "Perpanjang". Skrip server (lisensi/Kode.gs) perlu **deploy ulang**; tambahkan judul "Riwayat lepas" di I1 Sheet.
- Diuji di emulator (tablet API 33): dialog tampil, konfirmasi keluar muncul; skrip server diuji dengan tiruan Apps Script (lepas sah, ulang, palsu ditolak, batas).

## Perubahan 0.1.196: Asisten AI
- Editor → titik tiga "Pilihan lain" → **Asisten AI**: jendela kecil melayang (bisa digeser lewat kepalanya, diperbesar/diperkecil, dimuat ulang, dibuka di peramban) berisi situs ChatGPT, Claude, Gemini, Grok, DeepSeek, atau Perplexity. Pilihan situs dan ukuran diingat.
- Tanpa kunci API dan tanpa biaya dari aplikasi: pengguna masuk dengan akunnya sendiri di situs itu. Catatan di belakang jendela tetap bisa dipakai; teks dipindah lewat salin-tempel.
- Batas: Google sering menolak login Google di dalam WebView (Gemini), dan situs seperti Claude memakai pemeriksaan keamanan Cloudflare yang bisa lambat atau gagal di WebView; ikon peramban membuka situs yang sama di Chrome.
- Diuji di emulator (tablet API 33): panel tampil, ChatGPT termuat, pindah ke Claude, perbesar, tutup; tanpa crash. Uji monyet (4 × ±1.000–2.500 ketukan acak) tidak menemukan crash WInote.
- Skrip lisensi: halaman admin pembeli (`?admin`, deployment kedua) ada di lisensi/Kode.gs.

## Perubahan 0.1.197: Login Asisten AI bertahan
- Cookie WebView (tanda login ChatGPT, Claude, dll.) sekarang disimpan ke penyimpanan tiap halaman selesai dimuat, saat jendela ditutup, dan saat aplikasi berhenti (`CookieManager.flush()`). Sebelumnya cookie hanya ditulis berkala, sehingga login bisa hilang bila aplikasi dimatikan sistem tak lama setelah masuk.
- Uji emulator (tablet API 33, `kuki.sh`): cookie sesi yang sudah di-flush tetap ada setelah aplikasi dihentikan paksa. Login sungguhan ke situs AI tidak bisa diuji di emulator.

## Perubahan 0.1.198: Asisten AI lewat panel Chrome
- Laporan dari HP nyata: di jendela AI, Claude tetap minta login ulang dan setelah login halamannya putih. Penyebab pasti tidak bisa diuji tanpa akun (WebView sering ditolak login Google/verifikasi Cloudflare, dan tautan login lewat email terbuka di Chrome, bukan di WebView).
- Ikon peramban di jendela AI sekarang membuka situs yang sama sebagai **panel bawah Chrome** (Chrome Custom Tab, tinggi 62%, bisa diseret). Memakai login Chrome yang sudah ada, jadi tidak perlu masuk ulang dan login Google berfungsi. Bila Chrome tak mendukung panel, tampil layar penuh. Dependensi baru: `androidx.browser:browser:1.8.0`.
- Jendela AI menampilkan pesan bila halaman gagal dimuat (galat jaringan/HTTP) dan petunjuk memakai ikon peramban; `databaseEnabled` dinyalakan.
- Diuji di emulator (tablet API 33): ikon membuka Chrome tanpa crash. Perilaku panel bawah di HP nyata belum diuji.

## Perubahan 0.1.199: perbaikan login di jendela AI
- Dari video HP nyata (0.1.198): (1) Claude: login Google berhasil ("Anda login kembali ke Claude") lalu halaman putih; (2) ChatGPT: tombol Masuk mengalihkan ke `intent://chatgpt.com/msf/browser-entry…` sehingga muncul "Halaman web tidak tersedia (ERR_UNKNOWN_URL_SCHEME)".
- Perbaikan 1: jendela pop-up (`window.open`) sekarang dibuka sebagai lapisan sendiri di atas halaman utama (`setSupportMultipleWindows(true)` + `onCreateWindow`/`onCloseWindow`). Sebelumnya pop-up login Google menggantikan halaman Claude sehingga hasil login tidak kembali dan layar putih. Tombol Kembali menutup pop-up lebih dulu.
- Perbaikan 2: alamat `intent://`, `market:`, `tel:` dll. ditangani (pakai `browser_fallback_url` bila ada, atau buka aplikasi yang sesuai, atau tampilkan pesan) dan tidak lagi jadi halaman galat.
- Diuji di emulator (tablet API 33): ChatGPT termuat, tanpa crash. Alur login sungguhan (Google, aplikasi ChatGPT) tidak bisa diuji di emulator; perlu dicoba di HP.

## Perubahan 0.1.200: pustaka latar kertas + kirim teks ke AI
- **Pustaka latar kertas**: Pengaturan kertas → baris baru **Gambar saya**. Tombol "Tambah gambar" memilih beberapa gambar dari galeri sekaligus (maks. 12); semuanya tersimpan di pustaka dan tidak hilang saat latar diganti. Ketuk gambar di pustaka untuk memakainya (disalin ke catatan), tekan lama untuk menghapusnya dari pustaka (halaman yang sudah memakainya tidak berubah). Gambar latar lama yang belum ada di pustaka muncul sebagai "Simpan ke pustaka". Pustaka ikut dicadangkan (folder `latar/`); belum ikut sinkron Google Drive.
- **Kirim teks ke AI**: di jendela Asisten AI ada tombol **Kirim teks**, **Ringkas**, **Perbaiki**, **Terjemahkan**. Teks diambil dari kotak teks yang terpilih (atau teks PDF yang dipilih; bila tak ada pilihan, semua kotak teks di halaman), dimasukkan ke kolom chat (lewat skrip) dan juga disalin ke papan klip sebagai cadangan.
- Diuji di emulator (tablet API 33): 3 gambar masuk pustaka, dipilih dan diterapkan ke halaman; teks dengan awalan "Ringkas teks berikut:" masuk ke kolom ChatGPT. Belum diuji di HP nyata (pemilih galeri sungguhan, login situs AI).

## Perubahan 0.1.201: gambar bentuk sendiri (isi warna atau bingkai foto)
- **Sisipkan → Bentuk** dan **Sisipkan → Bingkai** sekarang punya tombol **Gambar bentuk sendiri**. Gambar garis tepi bentuk dengan satu goresan jari atau pena (ujungnya ditutup otomatis; goyangan tangan dirapikan), lalu pilih **Isi warna** (bentuk berwarna biasa: ubah isi, garis, teks di dalamnya, putar, ubah ukuran) atau **Jadi bingkai** (bingkai foto: seret gambar ke dalamnya atau ketuk Isi gambar, atur letak foto, tepi pudar).
- Bentuk yang digambar tersimpan di daftar **Bentuk saya** (maks. 40) di kedua pemilih, supaya bisa dipakai lagi sebagai bentuk berwarna atau bingkai; tekan lama untuk menghapus dari daftar. Bentuk di halaman tidak ikut berubah saat dihapus dari daftar.
- Teknis: bingkai punya jenis baru `FrameShape.CUSTOM` dengan titik tepi disimpan di berkas catatan (hanya untuk jenis ini; catatan lama tetap terbaca). Bentuk berwarna memakai jalur bebas yang sudah didukung (ikut tersimpan, diekspor ke PDF/PPTX seperti bentuk lain).
- Diuji di emulator (tablet API 33, `bentuk-saya.sh`).

## Perubahan 0.1.202: 20 templat catatan berwarna penuh, imut, dan hangat
- Pengaturan kertas → **Pola** (di dialog buku/catatan baru dan Pengaturan kertas) sekarang punya 20 templat baru yang menutupi seluruh halaman dengan warna pastel: **Jurnal harian** (mood, hari ini aku, yang bikin senang), **Syukur**, **Belajar** (poin penting, kata kunci, kertas tempel "Ingat!", ringkasan), **Rencana minggu** (7 kartu hari berwarna), **Tugas imut**, **Menu makan** (tabel pagi/siang/malam + daftar belanja), **Resep**, **Kebiasaan** (pelacak mingguan + mood), **Kopi senja**, **Bunga**, **Pelangi**, **Refleksi malam** (tema malam), **Kelinci**, **Beruang madu**, **Uang harian** (pemasukan/pengeluaran), **Jadwal pelajaran**, dan 4 kertas bergaris bertema: **Garis persik / mint / langit / lila**.
- Semua digambar dengan kode (bukan gambar), jadi tajam di semua ukuran kertas dan ikut diekspor ke PDF. Tulisan tangan dan gambar ditaruh di atasnya seperti biasa. Warna latarnya menggantikan warna kertas yang dipilih.
- Catatan lama aman: templat disimpan dengan nama, jadi urutan lama tidak terpengaruh.
- Diuji di emulator (tablet API 33, `templat-imut.sh`): 20 halaman diekspor ke PDF lalu dilihat satu per satu.

## Perubahan 0.1.203: koleksi stiker bawaan
- Sisipkan → **Stiker** sekarang punya bagian **Koleksi bawaan** dengan 5 paket stiker tembus pandang: **Dapur**, **Jurnal**, **Perencana**, **Bunga & buku**, dan **Kopi** (sekitar 130 stiker). Ketuk satu untuk menempelkannya ke halaman; setelah itu bisa digeser, diperbesar, dan diputar seperti stiker gambar lain.
- Gambar sumber beresolusi kecil, jadi stiker paling tajam dipakai pada ukuran kecil sampai sedang. Beberapa benda kecil yang saling menempel di lembar asal masih menjadi satu stiker kelompok.
- Disimpan di `assets/stiker/<paket>/` (±3 MB) dan disalin sekali ke penyimpanan aplikasi saat dibuka.
- Diuji di emulator (tablet API 33, `stiker.sh`).

## Perubahan 0.1.203: beranda baru
- **Beranda** dirancang ulang mengikuti konsep: kepala bergambar bukit hijau (digambar dengan kode, mengikuti warna tema) dengan sapaan menurut jam, deretan tombol pintas **Catatan Baru, Buku Baru, Pindai, Agenda, Lainnya**, lalu **Koleksi Buku** dengan pilihan sampul besar atau kecil (pilihan diingat).
- **HP:** bilah bawah Beranda, Cari, tombol **+** (catatan baru, buku baru, pindai dokumen), Agenda, dan Saya (cari, sinkron Google Drive, cadangan, sampah, tampilan aplikasi). **Tablet:** sidebar hijau berisi pintasan yang sama ditambah daftar buku berwarna.
- Semua fitur beranda lama tetap ada: cari, tenggat/agenda (dengan jumlah terlewat), sinkron, cadangan, sampah (dengan jumlah isi), tampilan aplikasi, buku baru, pilih banyak, seret untuk mengurutkan, sematkan, kunci, latar rak.
- Catatan Baru dan Pindai dari beranda menanyakan bukunya dulu.
- Layar menulis tidak diubah: tata letaknya di HP sudah sama dengan konsep.
- Stiker bawaan (0.1.203) ikut dirilis bersama beranda.

## Perubahan 0.1.204: panel fitur HP berupa kartu
- Di HP, pil Sisipkan/Suara/Tulisan/Alat/Halaman/PDF kini timbul (bayangan lembut) dan pil yang terbuka berwarna hijau penuh. Isinya muncul sebagai kartu melayang dengan panah kecil ke pil itu, fitur tersusun 5 kolom dengan ikon di kotak lembut.
- Ikon **Stiker** (kertas tempel) kini beda dari **Emoji** (wajah tersenyum). Tablet tidak berubah.

## Perubahan 0.1.205: beranda bisa diatur, daftar buku, warna bebas
- **Kepala beranda:** logo daun dihapus, tinggal tulisan **WInote**. Latarnya bisa diganti foto sendiri (Lainnya/Saya → **Ganti latar beranda**, kembali lewat **Latar beranda bawaan**). Bagian bawahnya selalu memudar ke latar rak, termasuk saat foto diganti.
- **Sapaan bisa diubah:** tekan lama "Selamat pagi" (atau Lainnya → **Ubah sapaan**) untuk mengisi sapaan dan kalimat di bawahnya. Kosongkan sapaan untuk kembali otomatis menurut jam; tombol **Bawaan** mengembalikan keduanya.
- **Tampilan daftar** buku yang sebenarnya: satu buku per baris (sampul kecil, judul, jumlah catatan), bisa di-scroll; tekan lama tetap membuka menu buku. Tablet: dua kolom.
- **Warna utama bebas:** Tampilan → Warna utama → **Bebas** membuka palet: sentuh atau geser kotak warna dan pita corak; contoh warnanya berubah mengikuti jari dan dipakai di seluruh aplikasi saat jari diangkat. Warna yang terlalu terang disesuaikan otomatis supaya tulisan di tombol tetap terbaca.
- **Layar menulis (HP):** latar bilah judul dan pil fitur kini sama dengan latar di sekitar kertas, tanpa garis pemisah.

## Perubahan 0.1.207

- **Pas-foto latar beranda**: setelah memilih foto, muncul layar untuk menggeser dan mencubit foto di dalam bingkai berbentuk kepala beranda, lalu *Terapkan*. Yang tampak di bingkai itulah yang disimpan (putaran EXIF ikut diperhatikan). Bagian bawah ditandai karena akan memudar.

## Perubahan 0.1.208

- **Warna sapaan**: di dialog Ubah sapaan ada pilihan warna tulisan (7 warna siap pakai + palet bebas). Warnanya juga dipakai judul di dalam buku.
- **Kepala bergambar di dalam buku**: layar isi buku memakai kepala seperti beranda (foto latar beranda atau gambar bawaan), judul buku besar, dan **keterangan buku** di bawahnya (tahan lama judul atau menu ⋮ → Ubah keterangan buku).
- **Pin penanda pilihan teks**: saat memilih kata (teks ketik maupun teks PDF) muncul dua pin di awal dan akhir pilihan yang bisa diseret. Tekan lama pilihan memunculkan menu tindakan di dekatnya (teks ketik: Potong, Salin, Tempel, Pilih semua; PDF: Stabilo, Garis bawah, Coret, Salin, dst.).
- **Lampiran**: Sisipkan → Lampiran menyimpan berkas apa saja di catatan; diketuk untuk dibuka dengan aplikasi lain.
- **Header & footer**: Halaman → Header & footer, dengan isian otomatis {judul}, {tanggal}, {hal}, {jumlah}; ikut ekspor dan cetak.
- **Atur posisi foto latar beranda**: menu Lainnya/Saya → *Atur posisi foto* membuka lagi layar pas-foto dari foto aslinya, di posisi terakhir, tanpa memilih foto ulang.
- **Tampilan ikut sinkron Google Drive**: tema (warna, mode, gaya kaca), latar rak, foto latar beranda beserta foto aslinya dan posisinya, sapaan dan warnanya, serta tampilan kisi/daftar sama di semua perangkat. Yang terakhir diubah di perangkat mana pun yang dipakai.
- **Teks minggir di sekitar gambar** (seperti Wrap Text di Word): foto baru otomatis membuat teks ketik di sekitarnya minggir; bisa dinyalakan/dimatikan per gambar lewat tombol *Teks minggir* saat gambar dipilih.

## Perubahan 0.1.209

- **Foto kepala per buku**: kepala layar isi buku otomatis memakai sampul foto buku itu (bila sampulnya foto), selain itu foto latar beranda. Lewat menu ⋮ bisa *Ganti foto kepala buku* (geser/cubit seperti di beranda), *Atur posisi foto kepala*, dan *Foto kepala bawaan*. Ikut sinkron ke perangkat lain.

## Perubahan 0.1.210

- **Kepala bergambar sampai tepi atas layar**: foto latar di beranda dan di dalam buku naik ke belakang status bar (ikon jam/baterai putih di atas foto). Setelah digulir, status bar diberi alas warna latar dan ikonnya kembali gelap.

## Perubahan 0.1.211

- **Warna & huruf tulisan**: menu Lainnya/Saya (dan ⋮ di dalam buku) → *Warna & huruf tulisan* untuk mengubah warna dan huruf (font bawaan, font tambahan, atau + Tambah font .ttf/.otf) sapaan, kalimat di bawahnya, judul Koleksi Buku, nama buku dan jumlah catatannya, judul dan keterangan di kepala buku, serta judul catatan dan tanggal/jumlah halamannya. Pilihan siap pakai, palet bebas, atau Bawaan (ikut tema). Ikut sinkron ke perangkat lain.

## Perubahan 0.1.212

- **Sinkron tampilan digabung per pengaturan**: sebelumnya perangkat yang terakhir mengubah apa saja menimpa seluruh tampilan di perangkat lain (mis. ganti warna tulisan di tablet bisa menghapus foto latar dari HP). Sekarang tiap pengaturan memakai nilai yang paling baru diubah, dari perangkat mana pun.

## Perubahan 0.1.213

- **Gradasi kepala lebih turun dan lebih halus**: foto/gambar kepala di beranda dan di dalam buku memanjang sedikit ke bawah dan memudar pelan (kurva lembut) sampai benar-benar menyatu dengan latar.

## Perubahan 0.1.214

- **Beranda lebih lega**: bar bawah (Beranda, Cari, +, Agenda, Saya) dan tombol + di pojok kanan bawah beranda dihapus; semua tindakannya sudah ada di tombol atas.
- **Menu samping tablet bisa disembunyikan**: tombol di pojok menu samping menyembunyikannya, tombol ☰ di kepala beranda memunculkannya lagi (tersimpan di perangkat ini).
- **Gaya tulisan** (dulu Warna & huruf tulisan): sekarang juga mengatur **ukuran** tiap tulisan (60–200%), dan menu samping tablet ikut bisa diatur warna, huruf, dan ukurannya.
- **Ukuran tulisan aplikasi**: Tampilan aplikasi → Ukuran tulisan aplikasi (80–140%) untuk seluruh menu, tombol, dan daftar; isi catatan di kertas tidak ikut berubah.

## Perubahan 0.1.215

- **5 paket stiker baru** (123 stiker, gaya senada dengan koleksi lama): Pita & label (pita judul kosong, label, kertas tempel, selotip hias termasuk motif kawung, polaroid, daftar tugas), Sekolah (PR, Kuis, UTS/UAS, Deadline!, label mata pelajaran, alat tulis), Kata semangat (Gas!, Mager, Healing dulu, Bismillah, …), Mood & cuaca (wajah mood, cuaca, pelacak minum air dan kebiasaan), Ramadan & Lebaran (pelacak puasa 30 hari, ketupat, bedug, lentera, THR, ucapan).
- **Menu stiker per tema**: pilihan tema tampil semua (tidak perlu digeser), dibagi "Milikku" dan "Koleksi bawaan".
- **Terakhir dipakai & Sering dipakai**: stiker yang baru/sering ditempel langsung ada di depan (khusus perangkat ini).
- **Tema stiker sendiri**: "Tema baru" untuk membuat tema, isi dengan gambar dari galeri atau tekan lama stiker di koleksi bawaan lalu pilih temanya; tema bisa diganti nama dan dihapus. Tema dan isinya ikut tersinkron lewat Google Drive.
- Stiker memanjang (pita, label) ditempel sedikit lebih panjang supaya tulisannya terbaca.

## Perubahan 0.1.216

- **Buku bacaan dengan bar kemajuan**: tahan kartu catatan → "Tandai sebagai buku bacaan". Kartunya menampilkan bar kemajuan dan keterangan ("Dibaca 40% · hal. 12/30", "Selesai dibaca"). Makin ke kanan berarti makin banyak yang dibaca; penuh di halaman terakhir. Datanya dari halaman terakhir dibaca di Mode baca (tercatat otomatis tiap pindah halaman, khusus perangkat ini).

## Perubahan 0.1.217

- **Kuas Gelembung di mode catatan** (menu alat tulis → Gelembung): huruf berisi warna dengan garis luar. Goresan yang bertemu atau bersilangan menyatu tanpa garis di antaranya.
- Bisa diatur: **warna garis luar** (warna alat), **warna isi** (palet + warna sendiri), dan **tebal garis luar** (0–14). Pengaturan diingat; goresan lama tetap memakai warnanya sendiri. Tersimpan di berkas halaman dengan penanda tambahan "BUB1", jadi versi lama tetap bisa membuka catatannya.

## Perubahan 0.1.218

- **Isi gelembung bisa transparan**: penggeser "Isi terlihat" (0–100%) di panel ketebalan kuas Gelembung. Di 0% isinya bening dan hanya garis luarnya yang tampak; bagian dalam benar-benar berlubang, jadi kertas dan tulisan di bawahnya terlihat. Warna isi bisa dipilih tanpa mengubah tingkat keterlihatannya.

## Perubahan 0.1.252

- **Unggah gambar/berkas di Asisten AI**: tombol unggah/lampiran di halaman AI (mis. "Unggah" di Claude, lampiran di ChatGPT/Gemini) sekarang membuka pemilih berkas Android; sebelumnya tidak terjadi apa-apa.
- **Panjang foto kepala** bisa diatur, terpisah untuk beranda (Tampilan beranda) dan daftar catatan (titik tiga › Tampilan daftar catatan): geser ke kanan supaya foto kepala memanjang ke bawah, ke kiri supaya lebih pendek. Ikut sinkron antarperangkat.

## Perubahan 0.1.251

Penyebab gerak patah-patah ditemukan dan diperbaiki (dari rekaman layar di Realme: buka/tutup catatan turun ke sekitar 30 bingkai per detik):
- **Layar yang bergerak digambar sekali saja**: selama zoom, geser, dan pudar, isi layar (kaca, foto, kertas) digambar SEKALI ke satu gambar di kartu grafis, lalu hanya gambar itu yang diperbesar/digeser/dipudarkan di setiap bingkai. Sebelumnya seluruh layar digambar ulang di setiap bingkai.
- **Latar buram kaca tidak dibuat ulang** setiap kali catatan atau buku dibuka (disimpan di ingatan), jadi tidak ada penggantian latar kaca di tengah gerak zoom.
- **Gambar kecil catatan, sampul, dan foto kepala langsung dari ingatan** sejak bingkai pertama; yang baru selesai dibaca di tengah gerak dipasang sesudah geraknya selesai.
- Rak di bawah layar menulis tidak digambar ulang di setiap bingkai gerak.

## Perubahan 0.1.250

Gerak perpindahan layar dibuat jauh lebih ringan:
- **Rak dan daftar catatan tetap siap di bawah layar menulis**: menutup catatan tidak lagi menyusun daftar catatan dari awal. Selama menulis, rak tidak ikut diperbarui setiap kali catatan disimpan (menulis tetap ringan); begitu catatan ditutup, isinya diperbarui sekali.
- **Pudar layar tanpa lapisan sementara**: saat layar memudar masuk/keluar, tembus pandangnya diterapkan langsung pada tiap gambar, bukan dengan menggambar seluruh layar ke lapisan sementara dulu di setiap bingkai.
- **Laju layar tinggi**: aplikasi meminta laju layar tertinggi HP (90/120/144 Hz). Di Android 15 ke atas juga meminta sistem tidak menurunkan laju layar untuk hemat daya saat ada gerak.

## Perubahan 0.1.249

Gerak perpindahan layar dibuat lebih halus (sebelumnya patah-patah di HP, terutama saat kembali ke beranda dan menutup catatan):
- **Beranda tidak disusun ulang** setiap kali kembali dari daftar catatan: beranda tetap siap di bawah daftar catatan (hanya tidak digambar), jadi geser-karet kembali ke beranda tidak tersendat.
- **Kaca tidak dihitung ulang di setiap bingkai** selama zoom atau geser: posisi kaca diukur terhadap layarnya sendiri, sehingga selama layar bergerak kaca tidak digambar ulang dan terang latarnya tidak diukur ulang.
- **Lengkung gerak lebih rata**: mulai pelan, paling cepat di sepertiga awal, lalu berhenti halus — geraknya tidak habis di awal, jadi bingkai yang sedikit telat tidak terlihat melompat.
- Jeda awal sedikit lebih panjang saat menutup catatan supaya daftar catatan sempat disusun sebelum gerak dimulai.

## Perubahan 0.1.248

**Gerak perpindahan layar** yang halus dan tidak terburu-buru:
- **Buka buku**: daftar catatan membesar (zoom) dari sampul buku yang diketuk, beranda di belakangnya ikut membesar sambil memudar.
- **Kembali ke beranda** (tombol kembali atau gestur kembali): daftar catatan bergeser keluar ke kanan, beranda masuk dengan pegas seperti karet (sedikit melar lalu memantul ke bentuk semula). Sama untuk kembali dari sub-buku ke buku induknya.
- **Buka catatan**: layar menulis membesar dari catatan yang diketuk; saat ditutup mengecil kembali ke tempat asalnya.
- **Menu tambah** (tombol + di dalam buku) dan jendela **Catatan baru** / **Buku baru** muncul menyembul dengan pegas lembut.

## Perubahan 0.1.247

- **Latar tersimpan**: setiap foto yang dipilih untuk latar atau foto kepala tersimpan dan bisa dipakai ulang kapan saja, di semua tempat: latar rak dan foto kepala beranda, latar isi buku dan foto kepala buku, serta latar layar menulis. Di jendela pilih latar (dan jendela foto kepala) ada deretan **Latar tersimpan**: ketuk **+** untuk menambah foto dari galeri HP (bisa terus ditambah), ketuk foto untuk memakainya lagi lalu atur posisinya. Tombol **Hapus** membuang foto dari daftar; latar yang sedang dipakai tidak ikut berubah.
- Latar dan foto kepala yang sedang dipakai sekarang otomatis dimasukkan ke Latar tersimpan saat pertama kali dibuka.
- Latar tersimpan ikut sinkron Google Drive (ditambah atau dihapus di satu perangkat, ikut di perangkat lain) dan ikut cadangan.

## Perubahan 0.1.246

- Tombol **+** (tambah halaman) di pojok kanan bawah layar menulis kini ikut **Tampilan layar menulis** seperti tombol kaca lain (warna kaca, transparansi, blur), tidak lagi memakai warna utama dari beranda.

## Perubahan 0.1.245

**Tiap tingkat punya Tampilan sendiri, masing-masing satu pintu** (tidak saling memengaruhi):
- **Beranda** (Lainnya / menu samping) › **Tampilan beranda**: latar rak, foto kepala (ganti, atur posisi, bawaan), ubah sapaan, gaya tulisan beranda (dengan label judul buku), gaya kaca beranda; lalu bagian **Seluruh aplikasi**: warna utama, mode terang/gelap, gaya tampilan, ukuran tulisan, dan lainnya. Item terpisah lama (Ganti latar beranda, Atur posisi foto, Latar beranda bawaan, Ubah sapaan, Gaya tulisan) digabung ke sini.
- **Daftar catatan** (titik tiga di dalam buku) › **Tampilan daftar catatan** (panel di bawah layar): latar isi buku, foto kepala buku, gaya tulisan di dalam buku, label judul catatan, dan **gaya kaca daftar catatan sendiri** (warna badan kaca, transparansi, blur, kilau, pembiasan) untuk semua buku. Gaya tulisan di dalam buku tidak ada lagi di beranda.
- **Layar menulis** (titik tiga) › **Tampilan layar menulis**: latar layar menulis, bentuk kertas (sudut, ring, pita, bening), gaya kaca, tulisan & ikon bilah, tanda tombol aktif. Latar layar menulis tidak ada lagi di Tampilan beranda; bentuk kertas pindah dari Pengaturan kertas (yang kini hanya pola, ukuran, arah, dan warna kertas).
- Di setiap menu dan panel tidak ada dua ikon yang sama.

## Perubahan 0.1.244

- **Gaya kaca layar menulis kini berdiri sendiri**, terpisah dari Tampilan aplikasi di beranda (nilai awalnya disalin sekali dari pengaturan yang sekarang, lalu terpisah):
  - **Warna kaca** mewarnai **semua** tombol dan bilah kaca di layar menulis (tombol bulat, pil Sisipkan sampai AI, wadah tombol, pil halaman, urungkan/ulangi, +, bilah kuas, bilah Mode baca, menu) dengan tulisan putih. "Bening" = kaca tanpa warna seperti sebelumnya.
  - **Transparansi kaca, Kekuatan blur, Kilau tepi, Pembiasan tepi** khusus layar menulis.
  - Di kaca berwarna, pil kelompok yang terbuka dan tombol fitur yang menyala memakai versi pucat warna kaca (tulisan gelap) supaya tetap beda; bisa diganti lewat "Tanda tombol aktif".
  - Pilihan "Bawaan" (ikut beranda) dihapus.

## Perubahan 0.1.243

- **Gaya kaca layar menulis** (titik tiga di kanan atas layar menulis, Liquid Glass): panel di bawah layar untuk mengatur kaca khusus layar menulis dan Mode baca, sementara bilah dan tombol di atasnya langsung terlihat berubah:
  - **Warna kaca** (15 pilihan + palet sentuh/geser) dan **Transparansi kaca** (0% padat sampai 100% bening), untuk tombol, bilah, wadah tombol, bilah kuas, menu, dan jendela di layar menulis.
  - **Tulisan & ikon bilah** dan **Tanda tombol aktif** (dipindah dari Gaya tulisan supaya tidak ada pengaturan ganda).
  - "Bawaan" = ikut Tampilan aplikasi. Beranda tidak ikut berubah. Ikut sinkron antarperangkat.
- Pita penanda kertas mengikuti warna kaca layar menulis.
- **Pengaturan kertas** pindah dari kelompok Halaman ke titik tiga di kanan atas layar menulis (tidak ada lagi di Halaman).

## Perubahan 0.1.242

- **Warna tulisan di layar menulis dan Mode baca bisa diatur** (Gaya tulisan › bagian "Layar menulis & Mode baca"), satu pengaturan untuk kedua mode:
  - **Tulisan & ikon bilah**: judul catatan, nomor halaman, ikon tombol, dan tulisan di bilah atas, wadah tombol, bilah kuas, dan bilah Mode baca.
  - **Tanda tombol aktif**: latar tombol fitur yang menyala, ikon Mode baca atau Cari yang aktif, tombol "Sunting", dan lencana.
  - "A" = otomatis. Menu dan jendela tidak ikut (punya warna panel sendiri). Ikut sinkron antarperangkat.
- Otomatis lebih terbaca di kaca gelap: warna utama yang gelap (mis. Daun) dibuat lebih terang untuk ikon aktif, tombol "Sunting", dan lencana; nomor halaman di bilah Mode baca kini ikut warna tulisan kaca (dulu tetap gelap).

## Perubahan 0.1.241

- **Warna hutan bawaan tidak bocor lagi ke kaca.** Bila latar rak dipilih (foto, warna, gradasi), semua kaca di aplikasi (tombol, bilah, menu, jendela, label) memburamkan latar itu, juga jendela dan menu yang dibuka dari luar beranda. Selama latar buram sedang dibuat (sesaat setelah layar dibuka) atau bila gagal dibuat, kaca memakai warna polos dari latar itu sendiri, bukan hutan hijau. Hutan hanya dipakai bila memang dipilih (latar layar menulis "Hutan", atau beranda tanpa latar pilihan).

## Perubahan 0.1.240

- **Satu slider "Transparansi kaca"** (Tampilan aplikasi › Atur gaya kaca…) menggantikan dua slider tombol dan bilah: mengatur semua kaca sekaligus, yaitu tombol, bilah, wadah tombol, menu samping, menu pilihan, jendela, dan label judul. 0% = padat, 70% = bawaan, 100% = paling bening.
- **Menu pilihan kaca** (Lainnya, titik tiga, dan semua menu lain) kini ikut pengaturan: kerapatannya ikut Transparansi kaca, warnanya ikut **Warna kaca** (Bening = putih susu, warna lain = kaca berwarna dengan tulisan putih). Menu digambar tanpa lensa pembiasan supaya potongan latarnya selalu tampil dan tidak tembus ke tulisan di belakangnya.
- **Jendela tindakan** (mis. Tampilan, Gaya tulisan, Sinkron, Cadangan, dan jendela lain) kini juga kaca di Liquid Glass: kerapatannya ikut Transparansi kaca, warnanya kaca susu yang diberi sedikit Warna kaca supaya isian dan tulisan di dalamnya tetap terbaca.

## Perubahan 0.1.239

- Perbaikan warna kaca di beranda, isi buku, dan pencarian: menu samping, label judul, menu, dan panel kaca lain dulu memburamkan latar hutan hijau bawaan yang tersembunyi, sehingga tampak kehijauan di atas foto latar rak. Sekarang yang diburamkan adalah latar yang benar-benar tampil (foto, warna, atau gradasi rak atau buku), sama seperti layar menulis.

## Perubahan 0.1.238

- **Label kaca di bawah sampul** (Liquid Glass): judul dan jumlah catatan di bawah sampul buku di beranda, serta judul dan tanggal di bawah catatan di dalam buku, kini berada di atas label kaca susu. Tetap terbaca walau foto latar terang di satu bagian dan gelap atau ramai di bagian lain. Label tidak berganti gaya saat digulir (tidak berkedip), dan kepadatannya ikut slider Transparansi tombol.
- Sakelar **Label judul berlatar kaca** di Gaya tulisan untuk mematikannya bila latar polos. Ikut sinkron antarperangkat.

## Perubahan 0.1.237

- **Warna kaca lebih banyak**: 15 pilihan (Bening, Daun, Mint, Toska, Langit, Laut, Lavender, Anggur, Mawar, Merah, Senja, Emas, Kopi, Grafit, Arang) berupa lingkaran warna, plus **Pilih…** untuk warna sendiri.
- **Palet warna sentuh dan geser** (terbuka langsung di jendela Gaya kaca saat "Pilih…" diketuk): kotak warna (geser kiri-kanan untuk kepekatan, atas-bawah untuk kecerahan) dan pita pelangi, dengan pil contoh yang langsung berubah warna dan kode warnanya. Warna kaca yang terlalu terang otomatis digelapkan sedikit supaya tulisan putih di atas kaca tetap terbaca. Palet yang sama kini dipakai semua pemilih "Warna sendiri" (pena, isi gelembung, sel tabel, kartu peta pikiran, gaya tabel).
- Warna kaca sendiri ikut sinkron ke perangkat lain. Keterangan "Kurangi transparansi" tidak lagi menyebut "khusus perangkat ini" (sejak 0.1.235 ikut sinkron).

## Perubahan 0.1.236

- Menu samping beranda (tablet) dengan warna kaca Bening: warna tulisannya kini mengikuti terang latar di belakangnya (putih di atas foto gelap), jadi tetap terbaca saat "Transparansi bilah dan wadah" dibuat padat. Keterangan slider itu kini menyebut menu samping beranda.

## Perubahan 0.1.235

Tampilan disinkronkan lebih lengkap antarperangkat (lewat Google Drive, yang terakhir diubah di perangkat mana pun dipakai di semua):
- **Foto latar layar menulis** kini ikut terkirim. Sebelumnya hanya pilihannya yang tersinkron, berkas fotonya tidak, jadi perangkat lain jatuh ke latar bawaan. Foto yang sudah dipasang sebelum versi ini ikut dikirim pada sinkron berikutnya, dan layar yang sedang terbuka memuat ulang fotonya begitu tiba.
- Ikut sinkron juga: ukuran tulisan aplikasi, "Kurangi transparansi", bilah alat ringkas/dijajarkan, dan kertas bawaan untuk catatan baru (pola, ukuran, arah, warna).
- Tetap khusus perangkat: "Ikut mode hemat baterai" (mengikuti baterai perangkat itu) dan buka/tutup menu samping beranda.

## Perubahan 0.1.234

Transparansi dipisah jadi dua slider di Tampilan aplikasi › Atur gaya kaca…:
- **Transparansi tombol**: tombol Sisipkan sampai AI, tombol bulat (kembali, cari, layar penuh, urungkan, ulangi), tombol halaman ‹ › dan +, serta tombol kaca di beranda.
- **Transparansi bilah dan wadah**: wadah tombol fitur, bilah kuas di bawah, bilah atas (tablet), daftar halaman, menu, dan panel kaca lain.

Keduanya 0% = padat, 70% = bawaan, 100% = paling bening. Pratinjau di atas slider kini berisi contoh pil tombol dan contoh bilah. Pengguna 0.1.232–0.1.233 yang sudah menggeser slider lama: nilainya dipakai untuk kedua slider.

## Perubahan 0.1.233

- Slider kini bernama **Transparansi tombol dan bilah** (Tampilan aplikasi › Atur gaya kaca…), dengan keterangan bagian yang diaturnya: wadah tombol, tombol Sisipkan sampai AI, bilah kuas di bawah, tombol halaman ‹ ›, dan panel kaca lain.
- Perbaikan: di latar menulis gelap dengan transparansi rendah, ubin fitur di dalam wadah (Teks, Centang, Gambar, …) dulu ikut jadi putih padat sehingga ikon putihnya hilang. Sekarang ubin tetap terlihat sebagai ubin di atas wadah yang padat.

## Perubahan 0.1.232

- **Transparansi tombol** (Tampilan aplikasi › Atur gaya kaca…): slider 0–100% menggantikan slider "Bening". 0% = tombol, pil, dan panel kaca padat tidak tembus sama sekali (paling mudah dibaca di atas kertas atau foto ramai); 70% = tampilan kaca seperti sebelumnya (bawaan); 100% = kaca paling tipis, hampir tak terlihat. Warna tulisan tetap mengikuti terang latarnya.
- **Animasi geser antar halaman** saat menyunting: halaman lama bergeser keluar dan halaman baru masuk dari samping dengan gerak halus yang melambat di akhir (±0,6 detik), lewat tombol ‹ ›, + halaman, daftar halaman, atau penanda. Ring dan pita kertas ikut bergeser. Mode baca tetap memakai animasi balik halaman seperti buku. Mengikuti pengaturan "Skala durasi animator" Android (mati bila animasi dimatikan).

## Perubahan 0.1.231

Tidak ada lagi dua tombol dengan fungsi yang sama di layar yang sama:
- **Isi buku**: tombol + bulat di pojok kanan bawah dihapus (sudah ada + di kepala). Tombol urutkan di kepala dihapus (ada di menu titik tiga). "Sub-buku baru" hanya di menu + . Buku kosong tidak lagi punya tombol "Catatan baru" sendiri, hanya petunjuk ke + di atas.
- **Beranda**: "Cari catatan" keluar dari menu Lainnya (sudah ada tombol cari di kepala). Tablet dengan menu samping terbuka: "Cari" keluar dari menu samping (ada kolom cari), tombol pintas Agenda dan Lainnya disembunyikan karena isinya sudah ada di menu samping; "Latar beranda bawaan" ditambahkan ke menu samping. Saat menu samping disembunyikan, Agenda dan Lainnya muncul lagi.
- **Editor**: tambah halaman hanya lewat + di pil halaman (dihapus dari kelompok Halaman dan dari bawah daftar halaman tablet). Impor PDF hanya di kelompok PDF (satu tombol, untuk PDF baru maupun digabung). Ekspor hanya di kelompok Alat.

## Perubahan 0.1.230

- Tombol kaca dalam satu bilah (bilah atas editor HP: kembali, cari, layar penuh, titik tiga, dan kelompok fitur; serta urungkan, ulangi, dan pil halaman di bawah) kini selalu bergaya sama. Sebelumnya tiap tombol mengukur terang latar di belakangnya sendiri, jadi di latar foto yang belang (mis. dinding batu) sebagian tombol jadi kaca susu putih dan tampak seperti sedang menyala. Sekarang satu bilah memakai satu ukuran terang bersama.

## Perubahan 0.1.229

- Tombol fitur yang sedang menyala (mis. Jari, Penggaris, Bentuk otomatis, Otomatis, Huruf besar, Laser, Animasi) kini jelas beda: kotak berwarna penuh (warna kaca atau warna utama), ikon putih, titik kecil di pojok, dan tulisan tebal. Sebelumnya warnanya pucat sehingga hampir sama dengan yang mati.
- Tombol Asisten AI tampil seperti kelompok biasa (hanya ikon kilaunya yang berwarna), supaya tidak dikira fitur yang sedang menyala.

## Perubahan 0.1.228

- **Kelompok baru "Presentasi"** di bilah fitur editor: Putar slide, Animasi, Papan tulis, dan Laser (pindah dari Alat).
- **Tombol "Asisten AI"** sejajar dengan Sisipkan sampai Presentasi, langsung membuka panel AI.
- **Kertas** (Pengaturan kertas) dan **Berdampingan** pindah ke kelompok Halaman.
- **Menu titik tiga** di editor tidak lagi mengulang fitur yang sudah ada di bilah atas, jadi pendek dan tidak terpotong di tablet mendatar. Isinya sekarang Hapus halaman dan Bersihkan halaman (di HP ditambah Daftar isi dan Mode baca).
- HP: kelompok fitur tersusun 4 × 2 (tulisan sedikit lebih kecil, tanpa panah) supaya delapan tombol muat tanpa baris tambahan.

## Perubahan 0.1.227

- **Teks minggir di sekitar bingkai (pigura) dan bentuk**: bingkai baru langsung membuat teks ketik di sekitarnya minggir. Bingkai lama dan bentuk bisa dinyalakan lewat tombol "Teks minggir" di bilah pilihan.
- **Teks mengikuti lekuk bentuknya**: bingkai lingkaran, oval, hati, bintang, bentuk sendiri, bingkai bertepi pudar, dan bentuk sisipan tidak lagi dianggap kotak; tiap baris teks berhenti tepat di tepi bagian yang terlihat (termasuk yang diputar).
- **Jarak teks dari benda bisa diatur** (gambar, bingkai, bentuk): tombol "Jarak" di bilah pilihan, Otomatis atau 0–60 poin. Tersimpan bersama catatan.

## Perubahan 0.1.226

- Layar cari kini memakai latar yang sama dengan beranda (Latar rak); bila latar rak bawaan, tetap latar tema (hutan di Liquid Glass).
- Kolom cari di Liquid Glass berupa pil kaca tanpa garis kotak; di HP petunjuknya dipendekkan jadi "Cari catatan…" supaya tidak terpotong.

## Perubahan 0.1.225

- Tombol kaca di kepala beranda dan isi buku (tombol pintas, tombol cari, tombol bulat) tidak lagi berkedip saat daftar digulir. Penyebabnya: kaca otomatis berganti antara kaca bening dan kaca susu setiap kali terang latar di belakangnya melewati batas. Sekarang kaca di atas foto kepala memakai satu gaya tetap, dan kaca lain baru berganti bila latarnya jelas lebih terang atau lebih gelap (ada jeda), serta tidak menggambar ulang isinya setiap kali bergeser.

## Perubahan 0.1.224

- **Kaca bening seperti gambar referensi**: di atas latar gelap kaca dibuat bening dengan tulisan putih, di atas latar terang jadi kaca susu bertulisan gelap (otomatis, diukur dari latar di belakangnya). Tepi kaca lebih tebal dan bercahaya, ada kilau di bagian dalam tepi.
- **Menu tindakan jadi kaca** (menu Lainnya, titik tiga, tombol +, dan semua menu lain di aplikasi). Kaca di menu dan dialog kini memotong latar dari posisi yang tepat di layar.
- Lembar kaca besar di belakang koleksi buku dan daftar catatan **dihapus**; tombol kisi/daftar tidak lagi menimpa jumlah buku.
- **Latar layar menulis** bisa diganti (Tampilan aplikasi → Ganti latar layar menulis…, atau Pengaturan kertas → Latar layar menulis…): Bawaan (meja abu-abu seperti dulu), Hutan, warna, gradasi, atau foto dari galeri. Satu untuk semua catatan; kaca di editor ikut memburamkan latar ini.
- Editor HP: tombol kembali, cari, layar penuh, dan titik tiga berupa tombol bulat kaca; urungkan dan ulangi jadi dua tombol bulat terpisah; tombol + halaman jadi gelembung hijau.
- **Bentuk kertas** (Pengaturan kertas, berlaku untuk semua catatan): sudut kotak atau bulat dengan lengkungan yang bisa diatur, ring di tepi kiri, pita pembatas, dan kertas bening 0–30%. Hanya di layar; ekspor PDF dan gambar tetap kertas biasa.
- **Gaya garis kuas**: Utuh, Putus-putus (potongan berujung bulat), atau Titik-titik, dengan panjang potongan dan jarak yang bisa diatur. Disimpan per kuas (Pena, Pensil, Kuas, Spidol, Qalam, Gelembung), ikut tersimpan di catatan dan ikut diekspor.

## Perubahan 0.1.223

- **Liquid Glass mengikuti desain kanvas**: beranda tablet dengan menu samping kaca berwarna yang melayang (sudut bulat, berjarak dari tepi, baris terpilih berupa pil kaca), tombol pintas dan kolom cari berupa pil kaca hijau, tombol bulat kaca di kepala, dan koleksi buku di dalam **lembar kaca besar** yang ikut naik saat digulir. Isi buku sama: catatan di lembar kaca, jumlah catatan di pil kaca, tombol + berupa kaca bulat. Sampul buku mengilap.
- **Layar menulis**: hutan terlihat di sekitar kertas; judul, kelompok fitur, dan bilah alat tablet jadi satu kapsul kaca melayang; daftar halaman jadi panel kaca di kiri; kelompok yang terbuka berupa pil kaca berwarna. Di HP: bilah judul bening di atas hutan, pil kelompok dan ubin fitur dari kaca, dok alat jadi kapsul kaca melayang. Semua tombol dan fitur lama tetap ada di tempatnya.
- **Pengaturan Gaya kaca** (Tampilan aplikasi → Atur gaya kaca…), dengan pratinjau langsung: Kekuatan blur, Bening, Kilau tepi, **Pembiasan tepi** (lensa di pinggir kaca, Android 13 ke atas), **Warna kaca** (Bening, Daun, Langit, Anggur, Senja), Kurangi transparansi, dan **Ikut mode hemat baterai**. Tombol Bawaan mengembalikan semuanya.
- Panel dan bilah kaca bersudut bulat kini melayang dengan bayangan lembut. Latar dan buramnya tetap dibuat sekali saja, jadi tidak memperlambat pena. Kaca dan Tampilan lama tidak berubah.

## Perubahan 0.1.222

- **Gaya tampilan Liquid Glass** (Tampilan aplikasi → Gaya tampilan → **Liquid Glass**): latar hutan berbokeh dengan daun (digambar dengan kode), kaca buram di bilah, pil, panel, dan dok alat, kilau di bagian atas kaca, serta tepi bercahaya dengan sedikit bias warna (merah muda–biru). Kepala beranda dan isi buku bawaan ikut jadi hutan yang memudar ke latar. Menu samping tablet jadi kaca bernuansa warna utama. Memilih Liquid Glass pertama kali dengan warna Anggur bawaan mengganti warna utama ke Daun (bisa diubah lagi).
- Bisa diatur: **Buram kaca** (0–40 dp), **Kilau tepi** (0–100%), Transparansi kaca, dan **Kurangi transparansi** (panel hampir padat, khusus perangkat ini). Mode gelap memakai hutan malam.
- Ringan: latar hutan dan salinan buramnya dibuat sekali per ukuran layar, lalu kaca hanya menampilkan potongannya. Tidak ada blur yang dihitung ulang saat menulis. Kaca, Tampilan lama, dan kertas tidak berubah.

## Perubahan 0.1.221

- Foto latar kepala beranda dan kepala buku kini berparalaks: saat daftar digulir, foto bergeser lebih lambat (sekitar 60% kecepatan isi) daripada tulisan dan kartu, jadi terasa berlapis.

## Perubahan 0.1.220

- Posisi halaman terakhir dibaca kini ikut sinkron antar perangkat (berkas `bacaan.json` di awan). Bar buku bacaan di HP dan tablet jadi sama; bila dibaca di dua perangkat, yang terbaru menang.

## Perubahan 0.1.219

- **Perbaikan kuas Gelembung**: goresan baru langsung menyatu dengan goresan di dekatnya begitu pena diangkat. Sebelumnya baru menyatu setelah layar digambar ulang (zoom atau geser). Penyebab: goresan baru hanya ditambahkan ke gambar sementara, tidak digambar ulang bersama goresan tetangganya.

## Perubahan 0.1.253: Kuas khat dan dua tombol melayang

- **Kuas khat baru** di ruang gambar (kategori Khat Arab): Khat Tsuluts, Khat Naskhi, Khat Riq'ah, dan Qalam Rata.
  Ujung pipih bersudut tegas, ukuran sampai **5000 px**, ekor meruncing bila disapu cepat, sekali ketuk menjadi titik
  belah ketupat, dan sudut qalam bisa diatur dari pil di bawah kanvas.
- **Beranda:** lima tombol diganti dua tombol melayang di kiri bawah. **+** (Catatan baru, Buku baru, Gambar baru,
  Pindai, Agenda) dan **gerigi** (Sinkron, Cadangan, Sampah, Tampilan beranda). Menu samping tablet tinggal Beranda
  dan daftar buku.
- Catatan, gambar, dan pindaian dari beranda memilih buku tujuan, dengan pilihan **Buku baru** di daftar itu.

## Perubahan 0.1.254
- **Alpha Lock di mode mencatat:** goresan baru hanya mewarnai tulisan tangan yang sudah ada (pena, pensil, kuas, spidol, qalam, stabilo, cat air). Sakelarnya ada di bilah alat, mati lagi tiap aplikasi dibuka.
- **25 kuas khat baru** di Gambar baru, dari Hijazi sampai Bihari termasuk varian Kufi dan Maghribi. Semua kuas Khat Arab bisa sampai 5000.
- Kuas **Kaligrafi** dan **Kaligrafi Basah** dihapus.
- Tombol **+** dan **gerigi** di beranda pindah ke kanan bawah.

## Perubahan 0.1.255
- **Panjang foto kepala** (beranda dan daftar catatan) tidak lagi menggeser buku atau catatan; fotonya memanjang di belakang isi.
- **Mode baca:** halaman yang dibalik dengan jari tidak lagi dianimasikan dua kali.

## Perubahan 0.1.256

- Mode mencatat: seret bulatan warna ke dalam bentuk tertutup untuk mengisinya. Isi berada di bawah tulisan, bisa diurungkan, dan warnanya bisa diganti dengan menyeret warna lain.

## Perubahan 0.1.257

- Seret-warna: garis tepi bentuk ikut berganti warna dan menyatu dengan isinya.
- Bentuk berwarna yang dipilih bisa dijadikan bingkai foto ("Jadikan bingkai"), lalu gambar diseret ke dalamnya.
- Menu pembuatan bingkai lama dihapus; bingkai yang sudah ada tetap bisa dipakai.
- Rekaman suara yang dipilih bisa dikirim ke Asisten AI: dilampirkan, dikirim sebagai teks, atau dibagikan ke aplikasi AI.

## Perubahan 0.1.258

- Beranda: tombol "+" punya pilihan "Rekam suara". Selesai merekam, pilih buku, lalu catatan baru berisi rekaman dibuat dan dibuka.
- Lisensi dimatikan sementara.

## Perubahan 0.1.259

- Rekam suara dari beranda tidak langsung merekam: ada tombol Mulai, lalu Jeda dan Selesai.
- Pintasan "Catatan cepat" membuka jendela Catatan baru; hasilnya tidak masuk buku dan tampil di "Catatan cepat" di atas daftar buku (tahan lama untuk memindahkan).
- Tombol "+" beranda punya "Kamera": foto lalu Buat catatan atau Buang.

## Perubahan 0.1.261

- Rekaman suara tetap berjalan saat layar mati atau aplikasi ditinggalkan, dengan notifikasi "WInote sedang merekam".

## Perubahan 0.1.262

- Bar kemajuan baca gaya Liquid Glass dengan balon persen. Warna gradasi, warna tulisan halaman, transparansi, dan kilap kaca bisa diatur di "Tampilan daftar catatan".
- Pilihan gaya "Kaca" dihapus; tinggal Liquid Glass dan Tampilan lama.

## Perubahan 0.1.263

- Kartu penjelasan mind map: model foto Polaroid, Foto penuh, Foto bulat, dan Foto samping; geser foto; lebar kartu; ambil foto dari kamera.
- Presentasi mind map: keterangan bisa tampil, muncul saat diketuk, atau disembunyikan; teks panjang dibagi per 4 baris.

## Perubahan 0.1.264

- Kartu penjelasan: semua model punya pengaturan yang sama (bingkai, tepi pudar, geser foto, bentuk, warna, gambar latar, lebar).

## Perubahan 0.1.265

- Presentasi mind map: pilih cara keterangan tampil sebelum mulai (bawaan: langsung tampil); kartu dan teks muncul halus, tinggi kartu tetap saat teks berganti, ada titik halaman.

## Perubahan 0.1.266

- Presentasi mind map: selain ide yang disorot, latar menggelap dengan halus; tingkat gelapnya bisa diatur sebelum mulai.

## Perubahan 0.1.267

- Kartu penjelasan: pilihan Tanpa kartu (hanya gambar dan penjelasan).

## Perubahan 0.1.268

- Kartu penjelasan: warna teks (preset dan palet bebas) dan perataan (kiri, tengah, kanan, kanan-kiri).

## Perubahan 0.1.269

- Presentasi mind map: latar bergerak — Langit malam, Langit sore, Hutan berkabut, atau foto/video sendiri. Lapisan latar bergeser dengan kecepatan berbeda saat sorotan berpindah.
- Jendela "Sebelum presentasi" kini selalu muncul (pilihan latar; keterangan kartu bila ada kartu).
- Di atas latar, tiap ide dan garis cabang diberi alas tipis supaya terbaca.

## Perubahan 0.1.270

- Presentasi mind map: alas di belakang ide kini bergradasi. Di jendela "Sebelum presentasi" bisa diatur gradasi tepi, kepekatan, dan warnanya (pilihan cepat atau palet), dengan contoh langsung.
- Alas gelap atau tipis: tulisan ide tanpa kotak otomatis jadi putih.

## Perubahan 0.1.271

- Presentasi mind map: lapisan gradasi kini baur lebar, menyatu mengikuti bentuk ide, garis cabang, dan kartu penjelasan.
- Lapisan gradasi bisa diaktifkan atau dinonaktifkan.
- Warna putih lapisan diganti putih murni.

## Perubahan 0.1.272

- Mind map: **Atur Urutan** presentasi — daftar bernomor (1, 2, 2.1), geser pegangan atau ketik nomor, Urungkan, Kembalikan urutan awal. Letak dan hubungan cabang tidak berubah. Cabang baru masuk paling akhir. Nomor tampil di peta saat menyunting. Urutan tersimpan dan dipakai presentasi serta rekamannya.
- Lapisan gradasi kini mengikuti bentuk asli ide, garis, dan isi kartu (bukan kotak pembungkusnya).

## Perubahan 0.1.273

- Presentasi kanvas: halaman jadi panggung, adegan bernomor, kamera terbang dan sekitarnya meredup. Bisa dari tombol "Presentasi kanvas" saat membuat catatan baru, atau "Susun kanvas" di tab Presentasi.
- Mode baca: tombol "Putar kanvas" di halaman kanvas.
- Halaman bisa dikecualikan lewat sakelar "Ikut presentasi".
- Mind map: tombol "Teks ide" untuk warna dan font tulisan; kartu penjelasan punya font judul dan font isi.

## Perubahan 0.1.274

- Layar Susun presentasi: tombol bawah tidak terpotong lagi (tablet mendatar: pengaturan di samping; bisa digulir).
- Pemasangan baru berisi 9 buku contoh bersampul, latar dan sapaan bawaan. Pengguna lama tidak berubah.

## Perubahan 0.1.275

- 13 templat gambar untuk latar beranda (rak) dan foto kepala, di atas "Latar tersimpan".
- Pemasangan baru memakai 9 sampul baru, latar meja, dan foto kepala jurnal. Pengguna lama tidak berubah.
- Buku contoh "Buku Bacaan" menjadi "Kumpulan Buku Bacaan".

## Perubahan 0.1.276

- Saat aplikasi dibuka, sampul bergambar, latar, dan foto kepala langsung tampil; warna polos tidak lagi berkedip.
- Latar Liquid Glass bawaan memakai foto meja. Latar hutan hijau berdaun dan pilihan "Hutan" dihapus.

## Perubahan 0.1.277

- Saklar **Jari** (menulis dengan sentuhan) pindah ke bilah judul, di tempat tombol cari. Terisi warna bila jari bisa menulis, polos bila hanya pena.
- Saklar Jari juga ada di bilah layar penuh (tablet di atas, HP di bawah).
- **Cari di catatan** pindah ke menu titik tiga kanan atas. Di Mode baca tombol cari tetap di bilah judul.
- Jari tidak lagi ada di kelompok Alat.

## Perubahan 0.1.278

- Layar penuh: bilah atas (menulis, baca, papan tulis) turun ke bawah area kamera.
- HP: menu atas presentasi mind map jadi satu baris ikon; bilah Papan tulis hanya judul, Laser, dan Selesai.
- HP: menu tekan lama jadi kotak ringkas, tombol Hapus tidak hilang lagi.
- Ganti halaman tidak lagi mengembalikan posisi dan perbesaran.
- Mode baca: animasi balik lama dibuang (hanya gulungan kertas), bayangan tidak keluar dari kertas.

## Perubahan 0.1.279

- Tablet: panel daftar halaman dibuka/ditutup lewat gagang di tepinya. Tombol bergambar buku di bilah atas dihapus (mirip ikon Mode baca).

## Perubahan 0.1.280

- Ruang gambar: menahan jari di **kertas kosong** tidak lagi mengambil warna (dulu warna kuas berubah jadi putih). Pipet tahan jari hanya aktif di atas goresan.
- Aksi › Preferensi: saklar **Tahan jari untuk ambil warna** (bawaan menyala). Tombol pipet tidak berubah.

## Perubahan 0.1.281

- Presentasi kanvas: antar frame kamera kini menjauh, bergeser, lalu mendekat dalam satu gerakan. "Geser halus" (cara lama) tetap bisa dipilih.
- Sekeliling frame bergradasi gelap dan buram. Tombol baru "Sorotan dan gerak" di menu atas: pilihan Lembut, Fokus, Sinema, serta Kepekatan, Kelembutan, Tingkat blur, Jarak blur, dan Jauhnya zoom out.
- Presentasi tetap dimulai dengan melihat seluruh kanvas; zoom ke frame pertama setelah layar diketuk.
- HP: menu atas presentasi berupa ikon, muat satu baris.

## Perubahan 0.1.282

- Presentasi kanvas: pengaturan sorotan dan gerak pindah ke layar Susun presentasi (tab "Sorotan dan gerak") dengan contoh langsung. Tombolnya di menu presentasi dihapus.
- Baru: "Masuk ke dalam frame" (gradasi gelap merambat ke dalam frame) dan "Kecepatan kamera".
- Mind map: "Kecepatan gerak kamera" di jendela "Sebelum presentasi".

## Perubahan 0.1.283

- Liquid Glass: menu dan jendela tidak lagi muncul dobel. Bayangan luar menu dibuang, menu langsung tertutup saat ditinggalkan, dan jendela muncul pekat serentak dengan sedikit membesar.

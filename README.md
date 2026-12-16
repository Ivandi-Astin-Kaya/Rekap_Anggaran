# RekapAnggaran

Aplikasi desktop berbasis **Java Swing**, **JDBC**, dan **MySQL** untuk membantu bendahara mencatat **Rancangan Anggaran Biaya (RAB)** dan **Realisasi Anggaran Biaya** per kegiatan, menghitung selisih secara otomatis, serta menampilkan **Dashboard Rekapitulasi Akhir Jabatan** beserta visualisasi diagram batang.

## Struktur Folder
- `config/db.properties` : Pengaturan koneksi database MySQL (jalur relatif).
- `data/schema.sql` : Skrip pembuatan database `db_rekap_anggaran` beserta tabel akun, periode, kegiatan, RAB, dan realisasi untuk instalasi baru.
- `src/rekapanggaran/` : Kode sumber Java (Main, Config, Model, DAO, Service, dan UI Swing).
- `pom.xml` : Konfigurasi Maven untuk MySQL, ekspor DOCX/XLSX (Apache POI), dan packaging executable `.jar`.

## Cara Menjalankan
1. Administrator/teknisi memasang dan menjalankan **MySQL Server**. Aplikasi tidak memasang atau menyalakan layanan MySQL.
2. Administrator mengatur host, port, nama database, username, dan password di `config/db.properties`. Akun tersebut harus diizinkan membuat database dan tabel serta menjalankan operasi data aplikasi.
3. Build dan jalankan aplikasi:
   ```bash
   mvn clean package
   java -jar target/RekapAnggaran.jar
   ```
   Saat startup, aplikasi membaca `data/schema.sql` yang dikemas di JAR, lalu memastikan database dan tabel tersedia sebelum login. Tidak perlu mengimpor skrip secara manual. Jalankan dari direktori proyek atau pastikan folder `config/` berada di direktori kerja agar pengaturan koneksi terbaca.
4. Pada setiap startup, initializer hanya membuat database/tabel yang belum ada. Aplikasi tidak membuat akun bendahara bawaan; administrator perlu menyiapkan akun awal seperti dijelaskan pada bagian Login.

Jika login belum tampil dan muncul pesan database belum siap, minta administrator memeriksa bahwa MySQL berjalan, nilai di `config/db.properties` benar, dan akun database memiliki izin yang dibutuhkan. Jangan menaruh kredensial database di README atau membagikannya.

## Periode Organisasi dan Database yang Sudah Ada

Skema instalasi baru membuat master `periode` dan mewajibkan `kegiatan.periode_id` dengan foreign key `ON DELETE RESTRICT`. Menjalankan ulang `data/schema.sql` pada database yang telah memiliki tabel tidak mengubah struktur tabel lama karena menggunakan `CREATE TABLE IF NOT EXISTS`.

Jika database Anda sudah mempunyai tabel `periode` dan relasi `kegiatan.periode_id`, pertahankan struktur serta nilai ID yang ada; jangan menghapus tabel, membuat ulang periode, atau mengisi ulang relasi kegiatan. Jika database masih memakai skema lama tanpa periode, `schema.sql` tidak melakukan migrasi atau backfill otomatis. Cadangkan database dan tentukan pemetaan setiap kegiatan ke periode yang benar secara eksplisit sebelum menambahkan kolom `NOT NULL` dan foreign key; jangan menetapkan periode berdasarkan tebakan.

## Mengelola dan Memilih Periode

Bendahara dapat menambah, mengubah, dan menghapus periode dari halaman **Periode**. Pemilih di bagian atas frame utama memilih periode aktif yang mencakup tanggal hari ini saat aplikasi dibuka; semua periode, termasuk yang nonaktif, tetap dapat dipilih untuk meninjau histori. Pilihan yang sama memfilter Dashboard, daftar kegiatan, sidebar event, dan ekspor Word/Excel.

Kegiatan baru hanya dapat menggunakan periode aktif. Saat kegiatan lama diedit, periode yang sudah terhubung tetap dipilih, termasuk jika periodenya nonaktif; tanggal kegiatan tidak dibatasi oleh rentang tanggal periode. Student dapat memakai pemilih periode dan melihat Dashboard serta dashboard event, tetapi tidak mendapat akses ke halaman CRUD periode.

## Login dan Akun Pengguna

Saat aplikasi dibuka, masukkan username dan password akun yang sudah tersimpan pada tabel `akun_pengguna`. Initializer memastikan tabel akun tersedia pada setiap startup; aplikasi tidak mengisi akun atau password default.

Administrator/teknisi menyiapkan akun bendahara pertama setelah aplikasi berhasil membuat database dan tabel. Password tidak disimpan sebagai teks biasa. Untuk membuat hash secara lokal:

1. Buka PowerShell interaktif di direktori proyek dan pastikan JDK tersedia (`javac` harus bisa dijalankan). Maven tidak diperlukan untuk langkah ini.
2. Kompilasi `PasswordHasher` beserta generator, lalu jalankan generator:

   ```powershell
   New-Item -ItemType Directory -Force target\password-hash-generator | Out-Null
   javac -d target\password-hash-generator src\rekapanggaran\service\PasswordHasher.java src\rekapanggaran\service\PasswordHashGenerator.java
   java -cp target\password-hash-generator rekapanggaran.service.PasswordHashGenerator
   ```

3. Masukkan password dua kali pada prompt terminal (karakter tidak ditampilkan), lalu salin hash yang dicetak.
4. Minta administrator memasukkan hash tersebut di MySQL, bukan password aslinya:

   ```sql
   INSERT INTO db_rekap_anggaran.akun_pengguna (username, password_hash)
   VALUES ('bendahara', 'HASH_PBKDF2_HASIL_GENERATOR');
   ```

Hash dibuat dengan PBKDF2-HMAC-SHA256, salt acak, dan 600.000 iterasi. Proses login mengambil akun menggunakan `PreparedStatement`, sehingga nilai username diperlakukan sebagai data dan bukan bagian dari perintah SQL. Jangan membagikan hash atau password akun.

## Ekspor Laporan Kegiatan

1. Pada halaman **Kegiatan**, buka dashboard event yang dipilih. Tombol **Export Word** dan **Export Excel** tersedia di baris judul dashboard event.
2. Pilih lokasi simpan. Aplikasi membuat file `.docx` atau `.xlsx` berisi ringkasan, tabel rancangan anggaran, tabel realisasi, dan total. Grafik tidak disertakan dalam ekspor untuk sementara.
3. Dokumen Word menggunakan Times New Roman 12 pt, spasi 1,5, kertas A4 potret, tabel dan kolom berlebar tetap proporsional di dalam margin, teks panjang dibungkus, header diulang, serta baris dijaga agar tidak terpotong. File Excel memakai lebar kolom proporsional tetap, dengan teks keterangan dan kategori dibungkus.

Pada **Dashboard** utama, tombol ekspor di sebelah judul membuat laporan berisi tabel **Ringkasan Kegiatan** dan **Anggaran per Kategori**. Dokumen Word dan workbook Excel mengikuti pengaturan format yang sama; kedua tabel pada workbook Excel tersusun vertikal dalam satu sheet bernama **Laporan**.

Dependensi laporan dikelola Maven: Apache POI `poi-ooxml` 5.4.1 untuk DOCX/XLSX. Jalankan `mvn clean package` untuk membangun ulang aplikasi beserta dependensinya.

Nilai ringkasan dihitung dari data event terpilih: **Total Pemasukan** merepresentasikan total RAB (pagu), **Total Pengeluaran** adalah total realisasi, **Sisa Anggaran** adalah RAB dikurangi realisasi, dan **Anggaran Terealisasi** adalah realisasi dibagi RAB. Skema saat ini tidak menyimpan pemasukan sebagai entitas terpisah. Format mata uang dan persentase ditulis konsisten, misalnya `Rp1.030.000` dan `98,75%`.

## Foto Bukti Realisasi

Foto bukti yang dipilih pada form Realisasi disalin oleh aplikasi ke folder `data/bukti-realisasi`; database menyimpan path relatif salinan tersebut pada `bukti_foto_path`. Jalankan aplikasi dengan direktori kerja proyek yang benar agar folder bukti ditemukan konsisten, dan sertakan folder `data/bukti-realisasi` dalam backup bersama database. Skema `data/schema.sql` mencantumkan kolom `tanggal_transaksi` dan `bukti_foto_path` untuk instalasi baru; skrip ini tidak memigrasikan database yang sudah ada. Foto lama tidak dihapus otomatis ketika bukti diganti atau baris realisasi dihapus.

## Backup dan Pemulihan

Database saja tidak cukup untuk memulihkan foto kuitansi: dump dan folder `data/bukti-realisasi` harus berasal dari set backup yang sama. Untuk hasil konsisten, tutup aplikasi sebelum backup agar tidak ada perubahan transaksi saat database dan berkas disalin. Simpan backup bertanggal di lokasi aman yang terpisah dari komputer aplikasi, dan batasi akses karena berisi data keuangan.

Contoh berikut dijalankan dari direktori proyek di PowerShell. Ganti tanggal dan nama pengguna sesuai lingkungan; opsi `--password` meminta password secara interaktif, jadi password tidak perlu ditulis di perintah:

```powershell
New-Item -ItemType Directory -Force backup\2026-12-16 | Out-Null
mysqldump --host=localhost --port=3306 --user=DB_USER --password --single-transaction --databases db_rekap_anggaran --result-file="backup\2026-12-16\db_rekap_anggaran.sql"
robocopy "data\bukti-realisasi" "backup\2026-12-16\bukti-realisasi" /E
```

Pastikan berkas SQL dan seluruh isi folder bukti tersimpan bersama dalam folder tanggal yang sama. Jika folder foto belum ada karena belum ada bukti yang disimpan, buat/simpan folder kosong agar isi set backup tetap jelas. Salin set backup ke media atau lokasi terpisah yang aman.

Untuk pemulihan, hentikan aplikasi dan minta administrator memastikan target database yang benar. Jika database tujuan sudah berisi data, buat backup kondisi saat ini dan sepakati prosedur pemulihan terlebih dahulu; jangan mengimpor dump ke database aktif secara sembarang karena import bukan penggabungan data yang aman. Contoh impor dijalankan dari **Command Prompt** Windows (bukan PowerShell), dengan akun yang berwenang:

```bat
mysql --host=localhost --port=3306 --user=DB_USER --password < backup\2026-12-16\db_rekap_anggaran.sql
```

Setelah database dipulihkan, kembalikan seluruh isi folder bukti ke lokasi relatif proyek yang sama:

```powershell
robocopy "backup\2026-12-16\bukti-realisasi" "data\bukti-realisasi" /E
```

Pulihkan dump dan direktori foto dari set tanggal yang sama sebelum membuka aplikasi. Verifikasi dashboard dan buka beberapa bukti foto untuk memastikan `bukti_foto_path` menemukan berkas yang benar. `CREATE TABLE IF NOT EXISTS` hanya memastikan tabel yang belum ada; perintah ini tidak memperbaiki atau memigrasikan tabel lama yang strukturnya berbeda. Perubahan skema database lama harus dicadangkan dan dimigrasikan administrator secara terpisah serta eksplisit.

## Akses Student

Akun dengan username `student` (huruf besar/kecil tidak dibedakan) hanya dapat melihat dashboard rekapitulasi dan dashboard masing-masing kegiatan melalui sidebar. Akun dengan username lain tetap mendapatkan akses pengelolaan bendahara. Pembatasan ini diterapkan pada tampilan aplikasi desktop; akses database secara langsung harus dibatasi melalui hak akses MySQL tersendiri.


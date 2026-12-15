# RekapAnggaran

Aplikasi desktop berbasis **Java Swing**, **JDBC**, dan **MySQL** untuk membantu bendahara mencatat **Rancangan Anggaran Biaya (RAB)** dan **Realisasi Anggaran Biaya** per kegiatan, menghitung selisih secara otomatis, serta menampilkan **Dashboard Rekapitulasi Akhir Jabatan** beserta visualisasi diagram batang.

## Struktur Folder
- `config/db.properties` : Pengaturan koneksi database MySQL (jalur relatif).
- `data/schema.sql` : Skrip pembuatan database `db_rekap_anggaran` beserta tabel akun, periode, kegiatan, RAB, dan realisasi untuk instalasi baru.
- `src/rekapanggaran/` : Kode sumber Java (Main, Config, Model, DAO, Service, dan UI Swing).
- `pom.xml` : Konfigurasi Maven untuk MySQL, ekspor DOCX/XLSX (Apache POI), dan packaging executable `.jar`.

## Cara Menjalankan
1. Jalankan layanan **MySQL** di komputer Anda (XAMPP / Laragon / MySQL Server / Homebrew).
2. Impor atau jalankan skrip `data/schema.sql` di MySQL untuk membuat database `db_rekap_anggaran`.
3. Sesuaikan username/password database di `config/db.properties` jika diperlukan.
4. Build dan jalankan via Maven:
   ```bash
   mvn clean package
   java -jar target/RekapAnggaran.jar
   ```
   *(Pastikan folder `config/` berada di direktori yang sama saat menjalankan `java -jar RekapAnggaran.jar` agar pengaturan koneksi terbaca).*

## Periode Organisasi dan Database yang Sudah Ada

Skema instalasi baru membuat master `periode` dan mewajibkan `kegiatan.periode_id` dengan foreign key `ON DELETE RESTRICT`. Menjalankan ulang `data/schema.sql` pada database yang telah memiliki tabel tidak mengubah struktur tabel lama karena menggunakan `CREATE TABLE IF NOT EXISTS`.

Jika database Anda sudah mempunyai tabel `periode` dan relasi `kegiatan.periode_id`, pertahankan struktur serta nilai ID yang ada; jangan menghapus tabel, membuat ulang periode, atau mengisi ulang relasi kegiatan. Jika database masih memakai skema lama tanpa periode, `schema.sql` tidak melakukan migrasi atau backfill otomatis. Cadangkan database dan tentukan pemetaan setiap kegiatan ke periode yang benar secara eksplisit sebelum menambahkan kolom `NOT NULL` dan foreign key; jangan menetapkan periode berdasarkan tebakan.

## Mengelola dan Memilih Periode

Bendahara dapat menambah, mengubah, dan menghapus periode dari halaman **Periode**. Pemilih di bagian atas frame utama memilih periode aktif yang mencakup tanggal hari ini saat aplikasi dibuka; semua periode, termasuk yang nonaktif, tetap dapat dipilih untuk meninjau histori. Pilihan yang sama memfilter Dashboard, daftar kegiatan, sidebar event, dan ekspor Word/Excel.

Kegiatan baru hanya dapat menggunakan periode aktif. Saat kegiatan lama diedit, periode yang sudah terhubung tetap dipilih, termasuk jika periodenya nonaktif; tanggal kegiatan tidak dibatasi oleh rentang tanggal periode. Student dapat memakai pemilih periode dan melihat Dashboard serta dashboard event, tetapi tidak mendapat akses ke halaman CRUD periode.

## Login dan Akun Pengguna

Saat aplikasi dibuka, masukkan username dan password akun yang sudah tersimpan pada tabel `akun_pengguna`. Tabel akun dibuat oleh `data/schema.sql` (jalankan ulang skrip ini pada database yang sudah ada untuk menambahkan tabelnya).

Password tidak disimpan sebagai teks biasa. Untuk membuat hash password secara lokal:

1. Buka PowerShell interaktif di direktori proyek dan pastikan JDK tersedia (`javac` harus bisa dijalankan). Maven tidak diperlukan untuk langkah ini.
2. Kompilasi `PasswordHasher` beserta generator, lalu jalankan generator:

   ```powershell
   New-Item -ItemType Directory -Force target\password-hash-generator | Out-Null
   javac -d target\password-hash-generator src\rekapanggaran\service\PasswordHasher.java src\rekapanggaran\service\PasswordHashGenerator.java
   java -cp target\password-hash-generator rekapanggaran.service.PasswordHashGenerator
   ```

3. Masukkan password dua kali pada prompt terminal (karakter tidak ditampilkan), lalu salin hash yang dicetak.
4. Masukkan hash tersebut secara manual di MySQL, bukan password aslinya:

   ```sql
   INSERT INTO akun_pengguna (username, password_hash)
   VALUES ('bendahara', 'TEMPEL_HASH_PBKDF2_DI_SINI');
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

## Akses Student

Akun dengan username `student` (huruf besar/kecil tidak dibedakan) hanya dapat melihat dashboard rekapitulasi dan dashboard masing-masing kegiatan melalui sidebar. Akun dengan username lain tetap mendapatkan akses pengelolaan bendahara. Pembatasan ini diterapkan pada tampilan aplikasi desktop; akses database secara langsung harus dibatasi melalui hak akses MySQL tersendiri.


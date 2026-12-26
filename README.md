# RekapAnggaran

Aplikasi desktop berbasis **Java Swing**, **JDBC**, dan **MySQL** untuk membantu bendahara mencatat **Rancangan Anggaran Biaya (RAB)** dan **Realisasi Anggaran Biaya** per kegiatan, menghitung selisih secara otomatis, serta menampilkan **Dashboard Rekapitulasi Akhir Jabatan** beserta visualisasi diagram batang.

## Struktur Folder
- `config/db.properties` : Pengaturan koneksi database MySQL (jalur relatif).
- `data/schema.sql` : Skrip pembuatan database `db_rekapanggaran` beserta tabel akun, periode, kegiatan, RAB, dan realisasi untuk instalasi baru.
- `data/migrations/` : Skrip migrasi satu kali untuk perubahan skema database lama yang harus dijalankan administrator.
- `src/rekapanggaran/` : Kode sumber Java (Main, Config, Model, DAO, Service, dan UI Swing).
- `pom.xml` : Konfigurasi Maven untuk MySQL, ekspor DOCX/XLSX (Apache POI), dan packaging executable `.jar`.

## Cara Menjalankan
1. Administrator/teknisi memasang dan menjalankan **MySQL Server**. Aplikasi tidak memasang atau menyalakan layanan MySQL.
2. Salin `config/db.properties.example` menjadi `config/db.properties`, lalu atur host, port, username, dan password untuk server lokal. Konfigurasi contoh sudah menargetkan `db_rekapanggaran`; jangan menyimpan kredensial pada file contoh atau README. Akun database harus diizinkan membuat database dan tabel serta menjalankan operasi data aplikasi.
3. Build dan jalankan aplikasi:
   ```bash
   mvn clean package
   java -jar target/RekapAnggaran.jar
   ```
   Saat startup, aplikasi membaca `data/schema.sql` yang dikemas di JAR, lalu memastikan database `db_rekapanggaran` dan tabel-tabel kosong tersedia sebelum login. Tidak perlu mengimpor skrip secara manual. Database dan tabel yang sudah ada tidak dihapus atau diisi ulang; database lama yang namanya berbeda tidak disentuh. Jalankan dari direktori proyek atau pastikan folder `config/` berada di direktori kerja agar pengaturan koneksi terbaca.
4. Pada setiap startup, initializer hanya membuat database/tabel yang belum ada. Aplikasi tidak membuat akun bendahara bawaan; administrator perlu menyiapkan akun awal seperti dijelaskan pada bagian Login.

Jika login belum tampil dan muncul pesan database belum siap, minta administrator memeriksa bahwa MySQL berjalan, nilai di `config/db.properties` benar, dan akun database memiliki izin yang dibutuhkan. Jangan menaruh kredensial database di README atau membagikannya.

## Integritas Item Anggaran

Skema item RAB dan realisasi menargetkan **MySQL 8.0.16 atau lebih baru**. Volume harus lebih besar dari nol, harga satuan boleh nol tetapi tidak boleh negatif, dan kategori biaya harus tepat salah satu dari `Gaji Upah`, `Perjalanan`, `Barang/Jasa`, atau `Bahan`. Kolom `jumlah` dibuat oleh MySQL sebagai hasil `ROUND(volume * harga_satuan, 2)` dan tidak boleh dikirim saat INSERT/UPDATE.

Untuk instalasi baru, aturan tersebut sudah ada di `data/schema.sql`. `CREATE TABLE IF NOT EXISTS` saat startup tidak memigrasikan tabel yang sudah ada. Administrator harus mencadangkan database dan folder `data/bukti-realisasi`, menghentikan aplikasi agar tidak ada penulisan selama migrasi, lalu menjalankan skrip satu kali secara manual pada database lama yang memakai skema item sebelumnya. Buka `data/migrations/001_enforce_budget_item_integrity.sql` di MySQL Workbench dan eksekusi seluruh skrip, atau jalankan dari Windows Command Prompt di direktori proyek:

```cmd
mysql --host=localhost --port=3306 --user=DB_USER --password < data\migrations\001_enforce_budget_item_integrity.sql
```

Ganti host/port/user sesuai konfigurasi. Opsi `--password` meminta password secara interaktif; jangan menaruh password pada command line atau file proyek. Server target migrasi adalah MySQL 8.0.16+ (migrasi ini tidak menambahkan dukungan khusus MariaDB). Migrasi memeriksa versi server, tabel, seluruh nilai volume/harga/kategori, serta kesesuaian `jumlah` lama terhadap hasil perkalian yang dibulatkan sebelum menjalankan `ALTER TABLE`.

Jika preflight menemukan record bermasalah, migrasi menampilkan hingga 50 record per tabel beserta ID, kategori, nilai lama, dan `jumlah` yang seharusnya, lalu berhenti tanpa mengubah tabel item atau data. Setelah backup, administrator harus memperbaiki record secara manual dan menjalankan migrasi kembali; aplikasi tidak menormalisasi data historis. Prosedur bantu migrasi dapat tertinggal setelah preflight gagal dan akan dibersihkan saat skrip dijalankan ulang. Jangan jalankan skrip pada database produksi sebelum backup dan pemeriksaan hasil preflight; DDL MySQL tidak dijamin rollback-transaksional jika terjadi kegagalan setelah ALTER dimulai.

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
   INSERT INTO db_rekapanggaran.akun_pengguna (username, password_hash)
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

## Backup

Menu **Backup** hanya ditampilkan untuk Bendahara. Frame menampilkan riwayat **Harian** dan **Bulanan**; snapshot dibuat otomatis, bukan melalui tombol manual. Pilih arsip berstatus **Berhasil**, tekan **Simpan Salinan ZIP**, lalu pilih lokasi tujuan untuk membuat salinan terverifikasi. Operasi ini tidak membuat snapshot baru, tidak mengubah ZIP sumber, database aktif, atau foto aktif. Arsip berstatus **Tidak valid** tidak dapat disalin sebagai backup sukses.

### Jadwal dan snapshot

- Setelah database siap saat startup, aplikasi memeriksa ZIP Harian valid untuk tanggal lokal hari ini. Snapshot awal hanya dibuat jika belum ada arsip valid; membuka ulang aplikasi pada tanggal yang sama tidak menulis ulang ZIP atau mengubah waktu pembaruannya. Saat aplikasi aktif, snapshot Harian diperbarui setiap **30 menit**; penutupan normal juga selalu mengambil snapshot terbaru.
- Hanya ada **satu ZIP Harian per tanggal**. Snapshot baru ditulis ke berkas sementara, diperiksa, lalu menggantikan ZIP tanggal itu secara atomik. ZIP lama yang valid tetap dipakai jika snapshot baru gagal atau terputus.
- Setelah snapshot Harian berhasil, aplikasi menyelaraskan ZIP Bulanan dengan **snapshot Harian valid paling baru yang tersedia pada bulan kalender tersebut**. Contohnya, jika tersedia snapshot tanggal 15, 18, dan 20, sumber Bulanan adalah tanggal 20. Jika snapshot Harian yang lebih baru dibuat atau snapshot pada tanggal sumber diperbarui, ZIP Bulanan yang sama diganti secara atomik; jika sumber tidak lebih baru, ZIP tidak ditulis ulang. Waktu sumber dicatat sebagai `sourceSnapshotAt` di `manifest.properties` dan ditampilkan pada kolom **Sumber Harian**.
- ZIP Bulanan bukan snapshot akhir bulan: arsip dapat dibuat atau diperbarui setelah snapshot Harian tersedia, dan hanya mencerminkan snapshot Harian valid terbaru yang sudah ada pada bulan itu. Jika belum ada snapshot Harian valid pada bulan berjalan, ZIP Bulanan baru tidak dibuat.
- Aksi **Sign out** hanya kembali ke login dan tidak membuat backup penutupan. Scheduler tetap berjalan selama proses aplikasi masih aktif.
- Saat ditutup normal, aplikasi menunggu refresh Harian lalu sinkronisasi Bulanan selesai dan diverifikasi sebelum keluar. Jika salah satu tahap gagal, arsip valid sebelumnya dipertahankan dan pengguna dapat mencoba lagi, membatalkan penutupan, atau memilih keluar dengan sadar tanpa snapshot terbaru.

### Isi ZIP, pemeriksaan, dan kegagalan

ZIP Harian maupun Bulanan berisi:

- `db_rekapanggaran.sql`: struktur dan data database yang dibaca melalui JDBC; tidak memerlukan `mysqldump`.
- `bukti-realisasi/`: salinan foto dari `data/bukti-realisasi`, dengan path relatif dipertahankan.
- `manifest.properties`: waktu snapshot, kategori, status, versi aplikasi, dan—untuk Bulanan—waktu snapshot Harian sumber (`sourceSnapshotAt`). ZIP tidak berisi password database atau `config/db.properties`.

Untuk memeriksa hasil, buka **Backup**, pilih tab yang sesuai, lalu tekan **Perbarui Riwayat**. Status **Berhasil** berarti arsip dapat dibuka dan lolos pemeriksaan kelengkapan dasar serta CRC ZIP; pada tab Bulanan, periksa juga tanggal/waktu kolom **Sumber Harian**. Pemeriksaan ini tidak membuktikan dump dapat diimpor atau data dapat dipulihkan. Untuk pemeriksaan isi tambahan, gunakan **Simpan Salinan ZIP**, lalu buka salinannya dengan pengelola arsip dan pastikan SQL, folder foto, serta manifest ada.

Backup dapat gagal jika MySQL tidak tersedia, koneksi/izin database bermasalah, foto atau folder bukti tidak dapat dibaca, disk penuh, folder arsip tidak dapat ditulis, atau pemeriksaan/pemindahan atomik gagal. Kegagalan dicatat di `backup/backup-scheduler.log`; ZIP parsial tidak ditampilkan sebagai berhasil dan arsip Harian valid sebelumnya tidak diganti. Akun database aplikasi perlu dapat membaca tabel, definisi tabel, dan metadata yang dicadangkan.

### Retensi dan batas perlindungan

- Retensi dijalankan setelah arsip baru berhasil diverifikasi: maksimal **14 ZIP Harian** (satu per tanggal) dan **12 ZIP Bulanan** (satu per bulan). Retensi tiap kategori terpisah. ZIP tidak valid tidak dihapus otomatis.
- Scheduler bekerja hanya saat proses aplikasi berjalan. Snapshot otomatis tidak dibuat ketika aplikasi tertutup; jika aplikasi baru dibuka lagi, startup hanya menangkap keadaan **tanggal aktual hari itu** dan tidak membuat arsip untuk hari-hari yang terlewat.
- Mati paksa, crash, atau kehilangan daya tidak dapat menjalankan backup penutupan. Snapshot terbaru yang berhasil dan publikasi atomik menjaga salinan ZIP valid terakhir, tetapi perubahan setelah snapshot tersebut mungkin tidak tercakup; interval 30 menit mengurangi, tetapi tidak menghilangkan, risiko kehilangan data.
- Hanya perubahan yang sudah tersimpan/di-commit ke MySQL yang dapat masuk dump. Isian form yang belum disimpan tidak otomatis masuk backup.
- Untuk mengurangi risiko, simpan salinan ZIP penting pada media/lokasi lain yang aman dan pertimbangkan UPS. Backup yang hanya berada pada komputer yang sama tidak melindungi dari kerusakan atau kehilangan perangkat.
- Restore/pemulihan belum tersedia di aplikasi. Versi lama mungkin pernah mendaftarkan job native; administrator perlu menonaktifkan task **`RekapAnggaran-Backup-Automatis`** Windows, LaunchAgent `com.rekapanggaran.backup.plist` macOS, atau unit timer systemd pengguna Linux bila job itu masih tertinggal.

Arsip ZIP berada di folder aplikasi: `backup/harian/` dan `backup/bulanan/`. Backup tidak mengubah database aktif atau file foto sumber.

## Akses Student

Akun dengan username `student` (huruf besar/kecil tidak dibedakan) hanya dapat melihat dashboard rekapitulasi dan dashboard masing-masing kegiatan melalui sidebar. Akun dengan username lain tetap mendapatkan akses pengelolaan bendahara. Pembatasan ini diterapkan pada tampilan aplikasi desktop; akses database secara langsung harus dibatasi melalui hak akses MySQL tersendiri.


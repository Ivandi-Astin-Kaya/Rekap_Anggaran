---
sessionId: session-261206-002825-1xfm
---

# Requirements

### Tujuan
Kurangi beban operasional Bendahara dengan membuat database dan tabel aplikasi otomatis saat startup, serta dokumentasikan penyiapan MySQL dan pemulihan backup yang mencakup catatan transaksi serta foto kuitansi.

### Perilaku dan batasan
- Sebelum layar login tampil, aplikasi memastikan database `db_rekap_anggaran` dan tabel-tabel yang didefinisikan skema tersedia. DDL menggunakan `CREATE DATABASE IF NOT EXISTS` dan `CREATE TABLE IF NOT EXISTS` dengan urutan yang menghormati foreign key.
- Inisialisasi aman dijalankan berulang kali: tidak melakukan `DROP`, `TRUNCATE`, reset isi tabel, seed akun default, atau backfill relasi secara tebakan.
- Jika MySQL tidak berjalan, kredensial salah, atau izin tidak cukup, startup berhenti dengan pesan yang menjelaskan bahwa penyiapan perlu dilakukan administrator; jangan membuka login yang akan gagal kemudian.
- MySQL Server tetap menjadi prasyarat. Panduan menyebut pihak penanggung jawab penyiapan lingkungan (administrator/teknisi), konfigurasi koneksi dan izin yang diperlukan, serta langkah menyiapkan akun bendahara awal.
- Panduan backup/restore mencakup dump database dan salinan folder `data/bukti-realisasi`, dengan cara memulihkan keduanya agar `bukti_foto_path` tetap menunjuk pada berkas yang benar.
- Inisialisasi bukan migrasi skema. `CREATE TABLE IF NOT EXISTS` tidak memperbarui tabel yang sudah ada tetapi berbeda struktur; perubahan database lama harus dicadangkan dan dimigrasikan terpisah secara eksplisit.

# Technical Design

### Implementasi saat ini
Aplikasi memakai Java 17, Swing, JDBC, dan MySQL Connector/J 8.3.0. `Main.main()` langsung menjadwalkan `LoginFrame` di EDT. `DatabaseConfig.getConnection()` hanya menghubungkan ke database yang sudah dikonfigurasi, sehingga database harus sudah ada. `data/schema.sql` telah memiliki `CREATE DATABASE IF NOT EXISTS` dan lima `CREATE TABLE IF NOT EXISTS` berurutan: `akun_pengguna`, `periode`, `kegiatan`, `rencana_anggaran`, dan `realisasi_anggaran`; skrip ini belum dikemas sebagai resource JAR atau dijalankan saat startup. `config/db.properties` berisi host, port, nama database, user, dan password. `README.md` saat ini meminta pengguna menjalankan SQL secara manual dan menyebut foto disimpan di `data/bukti-realisasi`.

### Keputusan desain dan alur
- Jalankan `DatabaseInitializer` sekali di `Main` sebelum membuat `LoginFrame`, mengikuti pilihan pengguna. Koneksi bootstrap bekerja dengan server MySQL tanpa memilih schema, membuat database jika belum ada, lalu memastikan tabel ada sebelum autentikasi.
- Pertahankan `data/schema.sql` sebagai sumber DDL tunggal dan sertakan berkas itu ke classpath JAR melalui konfigurasi resource `pom.xml`. `DatabaseInitializer` memproses hanya DDL yang relevan pada database terpilih serta mempertahankan urutan dependency tabel; jangan menggandakan definisi schema dalam DAO.
- Perluas `DatabaseConfig` untuk membuat koneksi server-level dan koneksi ke database yang dikonfigurasi, menggunakan nilai dari `config/db.properties`. Validasi nama database sebelum menyisipkannya sebagai identifier SQL; nilai data lain tidak dirangkai ke SQL.
- Jika bootstrap gagal, tampilkan pesan startup yang ramah di Swing dan jangan lanjut ke login. Kredensial database harus diberikan oleh administrator dengan hak untuk membuat database/tabel saat bootstrap; panduan juga menerangkan bahwa aplikasi tidak memasang atau menyalakan layanan MySQL.
- Dokumentasikan backup konsisten: hentikan sementara aplikasi atau gunakan dump konsisten, ekspor database dengan `mysqldump`, salin seluruh `data/bukti-realisasi` pada backup yang sama, simpan salinan di lokasi terpisah/aman, lalu restore database dan folder bukti ke lokasi relatif yang sama sebelum aplikasi dibuka.
- Tidak otomatis membuat akun dengan password bawaan. README mengarahkan administrator membuat akun pertama menggunakan prosedur hash yang sudah tersedia.

### Berkas dan komponen
- Baru: `src/rekapanggaran/config/DatabaseInitializer.java`.
- Ubah: `src/rekapanggaran/Main.java`, `src/rekapanggaran/config/DatabaseConfig.java`, `pom.xml`, `data/schema.sql` bila diperlukan untuk konsistensi DDL, dan `README.md`.

### Alur startup
```mermaid
graph LR
Main --> DatabaseInitializer
DatabaseInitializer --> DatabaseConfig
DatabaseInitializer --> SchemaResource
DatabaseConfig --> MySQLServer
MySQLServer --> AppDatabase
Main --> LoginFrame
LoginFrame --> AuthenticationDAO
AuthenticationDAO --> AppDatabase
```

### Risiko dan mitigasi
- Pengguna MySQL yang tidak memiliki izin membuat database/tabel tidak dapat menjalankan bootstrap pertama; tampilkan penyebab koneksi/izin dan minta administrator menyiapkan layanan atau hak akses yang sesuai.
- `IF NOT EXISTS` melindungi data dari pembuatan ulang, tetapi tidak memperbaiki skema lama yang tidak kompatibel; jelaskan batas ini dan larang migrasi otomatis/destruktif.
- SQL `USE` atau nama database tetap yang ada di skrip dapat berbeda dari `db.name`; initializer harus memilih database berdasarkan konfigurasi dan tidak menjalankan skrip pada schema yang salah.
- Backup yang hanya berisi dump SQL tidak cukup karena path bukti mengarah ke file terpisah; restore harus mengembalikan dump dan direktori foto dari set backup yang sama.

# Testing

### Validasi yang direncanakan
- Kompilasi Java 17 dan verifikasi `data/schema.sql` tersedia sebagai resource pada JAR hasil build.
- Pada database lokal/disposable, jalankan initializer dua kali; pastikan urutan foreign key valid, tabel tetap satu, dan record yang dibuat sebelum startup kedua tetap ada.
- Uji startup pada database belum ada, database/tabel sudah ada, MySQL tidak tersedia, serta user tanpa hak bootstrap; pastikan kegagalan disampaikan sebelum login.
- Pastikan initializer tidak mengandung operasi `DROP`, `TRUNCATE`, reset, atau backfill, dan tidak mengubah database pengguna untuk pengujian.
- Tinjau panduan README untuk langkah instalasi, pembuatan akun awal, dump, pencadangan direktori bukti, dan restore berpasangan.

# Delivery Steps

### ✓ Step 1: Tambahkan bootstrap skema database sebelum login
Saat aplikasi dijalankan, database dan tabel yang belum tersedia dibuat dari skema proyek sebelum form login dibuka.
- Tambahkan `DatabaseInitializer` untuk menyambungkan ke server MySQL, membuat database konfigurasi dengan `IF NOT EXISTS`, lalu mengeksekusi DDL tabel sesuai urutan foreign key.
- Perbarui `DatabaseConfig` untuk koneksi server dan koneksi database berdasarkan `config/db.properties`; validasi identifier nama database.
- Ubah `Main.main()` agar menjalankan initializer sebelum membuat `LoginFrame` dan menampilkan pesan startup yang jelas jika koneksi atau izin gagal.
- Paketkan `data/schema.sql` sebagai resource di `pom.xml`, tetap jadikan skrip itu sumber DDL tunggal, dan pastikan inisialisasi tidak melakukan operasi destruktif maupun seed akun default.

### ✓ Step 2: Dokumentasikan setup MySQL dan prosedur backup/restore
README menjelaskan tanggung jawab administrator lingkungan serta cara memasang, mengonfigurasi, mencadangkan, dan memulihkan database berikut foto bukti.
- Jelaskan bahwa administrator/teknisi memasang dan menjalankan MySQL serta mengatur koneksi/izin; Bendahara tidak perlu membuat tabel manual.
- Sertakan langkah menyiapkan `config/db.properties` dan akun bendahara pertama, tanpa password bawaan atau kredensial contoh yang dapat digunakan.
- Berikan contoh dump database dan instruksi menyalin `data/bukti-realisasi` sebagai satu set backup bertanggal; sarankan salinan terpisah dan aman.
- Jelaskan urutan restore: hentikan aplikasi, impor dump, pulihkan direktori bukti pada lokasi yang diharapkan, lalu verifikasi path foto dan buka aplikasi.
- Tegaskan bahwa `IF NOT EXISTS` bukan migrasi untuk skema lama yang berbeda; backup dan pemetaan/migrasi lama harus dilakukan administrator secara terencana.

### ! Step 3: Verifikasi bootstrap berulang dan keselamatan data
Bootstrap lolos validasi pada database uji tanpa menghapus atau mengubah record yang sudah ada.
- Jalankan initializer dua kali pada database disposable dan pastikan seluruh tabel/FK tersedia serta data yang telah dimasukkan tetap utuh.
- Uji jalur database baru, database yang telah memiliki tabel, layanan MySQL mati, dan izin yang tidak mencukupi; verifikasi startup error tampil sebelum login.
- Periksa resource schema di JAR, urutan DDL, tidak adanya operasi penghapusan/reset/backfill, serta kesesuaian prosedur backup dan restore di README.
- Jangan menjalankan bootstrap atau uji pemulihan yang mengubah database nyata milik pengguna.
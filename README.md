# RekapAnggaran

Aplikasi desktop berbasis **Java Swing**, **JDBC**, dan **MySQL** untuk membantu bendahara mencatat **Rancangan Anggaran Biaya (RAB)** dan **Realisasi Anggaran Biaya** per kegiatan, menghitung selisih secara otomatis, serta menampilkan **Dashboard Rekapitulasi Akhir Jabatan** beserta visualisasi diagram batang.

## Struktur Folder
- `config/db.properties` : Pengaturan koneksi database MySQL (jalur relatif).
- `data/schema.sql` : Skrip pembuatan database `db_rekap_anggaran` beserta tabel akun, kegiatan, RAB, dan realisasi.
- `src/rekapanggaran/` : Kode sumber Java (Main, Config, Model, DAO, Service, dan UI Swing).
- `pom.xml` : Konfigurasi Maven untuk dependensi MySQL dan packaging executable `.jar`.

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

## Akses Student

Akun dengan username `student` (huruf besar/kecil tidak dibedakan) hanya dapat melihat dashboard rekapitulasi dan dashboard masing-masing kegiatan melalui sidebar. Akun dengan username lain tetap mendapatkan akses pengelolaan bendahara. Pembatasan ini diterapkan pada tampilan aplikasi desktop; akses database secara langsung harus dibatasi melalui hak akses MySQL tersendiri.


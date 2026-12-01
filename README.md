# RekapAnggaran

Aplikasi desktop berbasis **Java Swing**, **JDBC**, dan **MySQL** untuk membantu bendahara mencatat **Rancangan Anggaran Biaya (RAB)** dan **Realisasi Anggaran Biaya** per kegiatan, menghitung selisih secara otomatis, serta menampilkan **Dashboard Rekapitulasi Akhir Jabatan** beserta visualisasi diagram batang.

## Struktur Folder
- `config/db.properties` : Pengaturan koneksi database MySQL (jalur relatif).
- `data/schema.sql` : Skrip pembuatan database `db_rekap_anggaran` dan 3 tabel (`kegiatan`, `rencana_anggaran`, `realisasi_anggaran`).
- `src/rekapanggaran/` : Kode sumber Java (Main, Config, Model, DAO, Service, UI).
- `pom.xml` : Konfigurasi Maven untuk manajemen dependensi `mysql-connector-j` dan packaging executable `.jar`.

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

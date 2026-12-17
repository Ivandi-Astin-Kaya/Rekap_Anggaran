---
sessionId: session-261206-002825-1xfm
---

# Requirements

### Tujuan
Tegakkan integritas item RAB dan realisasi pada MySQL selain validasi aplikasi, sehingga nilai biaya, kategori, dan jumlah hasil perhitungan tetap konsisten walaupun data ditulis dari jalur selain UI.

### Perilaku dan aturan data
- `volume` harus lebih besar dari nol. Ini mempertahankan aturan yang sudah diberlakukan oleh `AnggaranService.validasiItemAnggaran()`; volume nol tidak dianggap item anggaran yang bermakna.
- `harga_satuan` harus nol atau positif.
- `kategori_biaya` hanya boleh `Gaji Upah`, `Perjalanan`, `Barang/Jasa`, atau `Bahan`, sesuai pilihan di `DetailAnggaranPanel.KATEGORI_DEFAULT`.
- `jumlah` menjadi generated stored column dari `volume × harga_satuan`, dibulatkan dua desimal agar setara dengan `AnggaranService.hitungJumlah()` dan tipe nominal saat ini.
- Terapkan aturan yang sama pada `rencana_anggaran` dan `realisasi_anggaran`.
- Target server adalah MySQL 8.0.16 atau lebih baru. Aplikasi Java tetap dapat berjalan lintas platform; dukungan MariaDB khusus tidak ditambahkan pada perubahan ini.
- Migrasi database yang sudah berisi data harus berhenti tanpa mengubah data jika ditemukan volume/harga/kategori yang tidak valid atau `jumlah` yang tidak sesuai. Backup dan perbaikan data lama dilakukan sebelum migrasi diulang.
- Pesan kepada pengguna untuk penolakan constraint harus menjelaskan nilai mana yang perlu diperbaiki, bukan hanya menampilkan pesan teknis SQL mentah.

### Cakupan
- Perbarui DDL untuk instalasi baru dan sediakan migrasi eksplisit untuk database yang sudah ada; jangan mengandalkan `CREATE TABLE IF NOT EXISTS` sebagai migrasi dan jangan mengubah data historis otomatis.
- Perbarui validasi layanan, operasi INSERT/UPDATE DAO, penanganan error UI, dokumentasi versi database dan migrasi, serta tes unit/integrasi.
- Pertahankan format nominal dua desimal dan nilai `jumlah` yang telah sesuai dengan rumus; tidak mengubah kolom atau relasi lain.

# Technical Design

### Kondisi proyek saat ini
Proyek memakai Java 17, Swing, JDBC dengan MySQL Connector/J 8.3.0, serta JUnit 5. `data/schema.sql` mendefinisikan `volume DECIMAL(12,2)`, `harga_satuan DECIMAL(15,2)`, dan `jumlah DECIMAL(15,2)` sebagai kolom biasa pada kedua tabel item, tanpa CHECK untuk nilai biaya atau kategori. `RencanaDAO.insert/update` dan `RealisasiDAO.insert/update` saat ini mengirim `jumlah` secara manual. `AnggaranService.validasiItemAnggaran()` telah menolak volume `<= 0` dan harga negatif, tetapi hanya memeriksa kategori tidak kosong; pilihan UI kategori bersifat non-editable dan memuat empat kategori baku. `DetailAnggaranPanel` menangani `IllegalArgumentException` dan `SQLException`, tetapi error database saat ini ditampilkan mentah. `DatabaseInitializer` menjalankan `CREATE TABLE IF NOT EXISTS` saja, sehingga tidak memperbarui struktur database lama.

### Keputusan teknis dan migrasi
- Definisikan constraint dengan nama eksplisit untuk `volume > 0`, `harga_satuan >= 0`, dan `kategori_biaya IN ('Gaji Upah','Perjalanan','Barang/Jasa','Bahan')` pada kedua tabel.
- Pertahankan tipe `jumlah DECIMAL(15,2)` dan buat `GENERATED ALWAYS AS (ROUND(volume * harga_satuan, 2)) STORED`, supaya pembulatan sesuai perhitungan saat ini dan kolom tidak dapat ditulis manual.
- Perbarui `data/schema.sql` untuk instalasi baru. Tambahkan skrip migrasi satu kali pada direktori `data/migrations/` untuk MySQL 8.0.16+; migrasi mengecek versi server dan membuat pemeriksaan awal untuk nilai melanggar aturan atau jumlah yang tidak cocok sebelum melakukan DDL.
- Migrasi tidak boleh melakukan normalisasi atau penghapusan otomatis. Bila preflight menemukan record bermasalah, batalkan sebelum ALTER, sampaikan kategori/ID yang perlu diperiksa, dan minta backup serta koreksi manual sebelum menjalankan ulang.
- Jangan menjalankan migrasi ALTER otomatis dari `DatabaseInitializer`; dokumentasikan prasyarat, backup, pemeriksaan, dan urutan penerapan untuk administrator. SQL server-specific tidak membuat aplikasi bergantung pada OS.

### Perubahan komponen
- `AnggaranService.validasiItemAnggaran()` menjadi satu sumber validasi kategori baku, volume positif, dan harga nonnegatif; kategori tetap divalidasi walaupun nilai datang di luar JComboBox.
- `RencanaDAO` dan `RealisasiDAO` tetap membaca `jumlah`, tetapi menghapus kolom dan parameter `jumlah` dari INSERT/UPDATE agar MySQL yang menghitungnya.
- `DetailAnggaranPanel` menampilkan pesan ramah untuk pelanggaran constraint MySQL yang dikenal (kategori, volume, harga, atau kolom generated) dan mempertahankan detail teknis untuk logging/diagnostik.
- `README.md` menjelaskan baseline versi server, arti volume harus positif, migrasi aman untuk instalasi lama, dan tindakan jika pemeriksaan awal menemukan data bermasalah.

### Alur komponen
```mermaid
graph LR
DetailAnggaranPanel --> AnggaranService
AnggaranService --> RencanaDAO
AnggaranService --> RealisasiDAO
RencanaDAO --> MySQL
RealisasiDAO --> MySQL
SchemaAndMigration --> MySQL
MySQL --> GeneratedJumlah
```

### Risiko
- CHECK constraint tidak ditegakkan oleh MySQL sebelum versi 8.0.16; migrasi harus memeriksa versi server dan berhenti jelas jika baseline tidak terpenuhi.
- Mengubah `jumlah` menjadi generated mengubah sumber kebenaran. Preflight harus membandingkan nilai lama dengan produk yang dibulatkan dua desimal agar migrasi tidak diam-diam mengubah total historis.
- DDL MySQL dapat melakukan implicit commit; jangan mengklaim migrasi rollback-transaksional. Gunakan backup sebelum migrasi dan jalankan hanya setelah seluruh pemeriksaan awal lolos.

# Testing

### Validasi yang direncanakan
- Uji `AnggaranService` menerima volume positif, menolak nol/negatif, menerima harga nol, menolak harga negatif, menerima empat kategori resmi, dan menolak kategori lain.
- Dengan MySQL 8.0.16+ disposable, uji CHECK pada kedua tabel untuk tiap constraint, lalu verifikasi `jumlah` dihitung dari perkalian yang dibulatkan dua desimal dan tak dapat ditentukan manual saat INSERT/UPDATE.
- Uji migrasi terhadap skema lama bersih, serta database salinan berisi volume/harga/kategori tidak valid atau `jumlah` tidak cocok; kasus bermasalah harus berhenti tanpa perubahan data/skema.
- Uji jalur UI saat database menolak data dengan pesan yang mudah dipahami; pastikan exception teknis tetap dapat ditelusuri untuk diagnosis.
- Kompilasi Java 17 dan jalankan tes JUnit yang tersedia; tidak menjalankan migrasi terhadap database pengguna.

# Delivery Steps

### ✓ Step 1: Tegakkan aturan integritas dalam skema baru dan migrasi MySQL
Instalasi baru dan database lama memiliki CHECK serta kolom `jumlah` generated dengan aturan yang sama tanpa koreksi historis diam-diam.
- Perbarui `data/schema.sql` untuk kedua tabel dengan `CHECK (volume > 0)`, `CHECK (harga_satuan >= 0)`, whitelist kategori baku, dan `jumlah DECIMAL(15,2) GENERATED ALWAYS AS (ROUND(volume * harga_satuan, 2)) STORED`.
- Tambahkan skrip migrasi eksplisit MySQL 8.0.16+ di `data/migrations/`; verifikasi versi server serta preflight seluruh data lama sebelum ALTER.
- Batalkan migrasi tanpa DDL jika ada volume/harga/kategori yang melanggar aturan atau `jumlah` lama tidak sama dengan hasil pembulatan produk; jangan mengubah record otomatis.
- Verifikasi DDL dan migrasi pada database disposable bersih serta salinan dengan data bermasalah; pastikan data/skema pada kasus gagal tetap utuh.

### ✓ Step 2: Selaraskan validasi aplikasi, DAO, pesan UI, dan panduan operasi
Input melalui UI divalidasi konsisten dan seluruh penulisan mengandalkan `jumlah` hasil database tanpa mengirim kolom generated.
- Perkuat `AnggaranService.validasiItemAnggaran()` untuk whitelist kategori, `volume > 0`, dan `harga_satuan >= 0`, dengan pesan validasi yang sesuai.
- Hapus `jumlah` dari daftar kolom, placeholder, dan parameter INSERT/UPDATE pada `RencanaDAO` serta `RealisasiDAO`; pertahankan pembacaan `jumlah` dari ResultSet.
- Petakan error CHECK/generated-column yang relevan pada `DetailAnggaranPanel` menjadi pesan pengguna yang jelas, sambil mempertahankan penyebab SQL untuk diagnosis.
- Tambahkan/ubah tes `AnggaranService` dan tes integrasi DAO untuk kedua tabel; perbarui `README.md` tentang versi MySQL minimum, backup, preflight, serta prosedur migrasi data lama.
- Kompilasi Java 17 dan jalankan tes yang dapat dijalankan pada lingkungan aman; jangan mengeksekusi migrasi pada database pengguna.
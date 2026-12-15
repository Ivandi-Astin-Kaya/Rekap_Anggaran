---
sessionId: session-261206-002825-1xfm
---

# Requirements

### Tujuan
Lindungi data keuangan terkait kegiatan dengan mencegah penghapusan kegiatan yang masih memiliki item RAB atau realisasi, serta berikan informasi jumlah item yang terkait.

### Perilaku yang diharapkan
- Sebelum penghapusan, hitung jumlah baris pada `rencana_anggaran` dan `realisasi_anggaran` untuk kegiatan yang dipilih.
- Jika salah satu jumlah lebih dari nol, batalkan penghapusan dan tampilkan pesan yang menyebut jumlah item RAB dan realisasi secara terpisah.
- Jika kedua jumlah nol, tampilkan konfirmasi yang menyertakan kedua jumlah dan jelaskan bahwa kegiatan saja yang akan dihapus.
- Jika `DELETE` tetap ditolak foreign key karena ada data yang masuk setelah pemeriksaan awal, tampilkan pesan ramah bahwa kegiatan masih memiliki data anggaran dan belum dapat dihapus.
- Seluruh query nilai kegiatan tetap menggunakan JDBC `PreparedStatement`.

### Batasan
- Gunakan kebijakan hard-delete hanya untuk kegiatan tanpa item anak; fitur arsip/soft delete tidak termasuk dalam lingkup ini.
- Database aktual pengguna telah diubah ke `ON DELETE RESTRICT` untuk `fk_rencana_kegiatan` dan `fk_realisasi_kegiatan`; jangan menjalankan migrasi atau menghapus data pada database tersebut.
- Selaraskan `data/schema.sql` agar instalasi baru juga memakai `ON DELETE RESTRICT` tanpa `ON UPDATE CASCADE` untuk kedua foreign key anak tersebut.

# Technical Design

### Implementasi saat ini
Aplikasi memakai Java 17, Swing, JDBC, dan MySQL Connector/J. `KegiatanPanel.hapusKegiatan()` saat ini menampilkan konfirmasi yang mengatakan RAB dan realisasi ikut terhapus, lalu memanggil `KegiatanDAO.delete()` langsung. `KegiatanDAO` belum memiliki query hitung item. Database aktual sudah memakai `RESTRICT` menurut pengguna, tetapi `data/schema.sql` masih mendefinisikan `ON DELETE CASCADE` untuk `fk_rencana_kegiatan` dan `fk_realisasi_kegiatan`. `PeriodePanel.hapusPeriode()` merupakan pola lokal untuk memetakan MySQL error `1451` atau SQLState `23000` menjadi pesan yang mudah dipahami.

### Keputusan desain dan alur
- Tambahkan metode pada `KegiatanDAO` yang memakai satu query `PreparedStatement` dengan subquery `COUNT(*)` terpisah untuk RAB dan realisasi, dan mengembalikan pasangan jumlah yang dapat ditampilkan UI.
- Ubah `KegiatanPanel.hapusKegiatan()` agar memeriksa jumlah sebelum konfirmasi. Jika ada item, tampilkan jumlah masing-masing dan hentikan proses; jika nol, minta konfirmasi dengan jumlah nol dan lanjutkan penghapusan kegiatan saja.
- Pertahankan `ON DELETE RESTRICT` sebagai perlindungan database terhadap item yang ditambahkan setelah pemeriksaan. Tangani error code `1451` atau SQLState `23000` pada operasi hapus dengan pesan yang jelas; error SQL lain tetap menggunakan jalur error database umum.
- Ubah kedua constraint child-to-parent pada `data/schema.sql` menjadi `ON DELETE RESTRICT` dan hilangkan `ON UPDATE CASCADE` yang tidak diperlukan untuk ID auto-increment. Jangan jalankan perubahan skema pada database aktual yang sudah diperbarui.

### Berkas yang terlibat
- Ubah: `src/rekapanggaran/dao/KegiatanDAO.java`, `src/rekapanggaran/ui/KegiatanPanel.java`, dan `data/schema.sql`.

### Alur komponen
```mermaid
graph LR
KegiatanPanel --> KegiatanDAO
KegiatanDAO --> MySQL
KegiatanPanel --> UserMessage
MySQL -->|RESTRICT| KegiatanDAO
```

### Risiko dan mitigasi
- Hitungan dapat berubah antara pemeriksaan dan `DELETE`; FK `RESTRICT` tetap menjadi perlindungan atomik terakhir dan kegagalannya dipetakan ke pesan ramah.
- `SQLState 23000` dapat menandai beberapa pelanggaran integritas; konversi ke pesan spesifik hanya dilakukan pada operasi hapus kegiatan, dan error lainnya tetap ditampilkan sebagai kegagalan database umum.
- `CREATE TABLE IF NOT EXISTS` tidak mengubah constraint database lama; dokumentasikan bahwa perubahan skema di sini berlaku untuk instalasi baru dan database pengguna tidak dimigrasikan otomatis.

# Testing

### Validasi yang direncanakan
- Kompilasi source dengan Java 17 dan periksa binding parameter query hitung serta definisi kedua constraint pada `data/schema.sql`.
- Pada database uji, pastikan hitungan nol ketika tidak ada anak dan nilai RAB/realisasi yang benar ketika hanya satu atau keduanya memiliki baris.
- Pastikan UI memblokir penghapusan ketika ada item dan pesannya menyertakan dua jumlah; saat keduanya nol, konfirmasi menampilkan jumlah sebelum menghapus hanya kegiatan.
- Simulasikan/validasi SQLState `23000` atau kode `1451` ketika delete dibatasi dan pastikan pesan ramah ditampilkan; jangan menjalankan penghapusan uji pada database pengguna.

# Delivery Steps

### ✓ Step 1: Tambahkan hitungan item dan constraint protektif
DAO dapat mengembalikan jumlah RAB dan realisasi per kegiatan, sementara skema instalasi baru menolak penghapusan parent yang masih direferensikan.
- Tambahkan metode hitung di `KegiatanDAO` yang memakai `PreparedStatement` dan mengembalikan jumlah RAB serta realisasi dalam satu hasil.
- Perbarui `fk_rencana_kegiatan` dan `fk_realisasi_kegiatan` dalam `data/schema.sql` ke `ON DELETE RESTRICT`, tanpa `ON UPDATE CASCADE`.
- Pastikan tidak ada migrasi otomatis atau perubahan yang dijalankan pada database aktual pengguna.
- Verifikasi query hitung untuk data kosong dan kombinasi jumlah item di database uji, serta tinjau definisi constraint.

### ✓ Step 2: Terapkan alur hapus aman dan pesan constraint yang jelas
UI menolak penghapusan kegiatan yang masih memiliki RAB/realisasi dan hanya meminta konfirmasi untuk kegiatan tanpa item terkait.
- Perbarui `KegiatanPanel.hapusKegiatan()` untuk mengambil kedua jumlah sebelum menampilkan dialog.
- Saat item masih ada, tampilkan jumlah RAB dan realisasi lalu hentikan proses tanpa memanggil `delete`.
- Saat tidak ada item, tampilkan konfirmasi berisi jumlah nol dan hapus kegiatan hanya setelah pengguna menyetujui.
- Tangani error code `1451` atau SQLState `23000` di operasi hapus untuk kondisi perubahan bersamaan; pertahankan pesan umum untuk error database lain.
- Verifikasi kompilasi Java 17 dan skenario UI/database tanpa menghapus data dari database pengguna.
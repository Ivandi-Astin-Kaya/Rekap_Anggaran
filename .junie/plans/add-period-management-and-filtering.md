---
sessionId: session-261206-002825-1xfm
---

# Requirements

### Tujuan
Tambahkan tanggal transaksi serta pemilihan, penyimpanan, dan penampilan foto bukti pada CRUD realisasi anggaran dengan tetap kompatibel terhadap data yang sudah ada.

### Perilaku yang diharapkan
- Form Realisasi menerima `tanggal_transaksi` dengan format tanggal yang jelas, mengisinya dengan tanggal hari ini untuk entri baru, dan memuat nilainya saat baris diedit.
- Tabel Realisasi menampilkan tanggal transaksi pada setiap baris.
- Pengguna dapat memilih foto bukti nota/kuitansi; aplikasi menyalin file ke folder bukti yang dikelola aplikasi dan menyimpan path salinan pada `bukti_foto_path`.
- Tabel Realisasi menyediakan tombol lihat foto per baris; klik membuka pratinjau gambar. Baris tanpa foto atau dengan file yang hilang menampilkan status yang informatif tanpa menggagalkan layar.
- Saat mengedit, foto yang sudah tersimpan tetap dipertahankan jika pengguna tidak memilih pengganti.
- Query `RealisasiDAO` menyebut nama kolom secara eksplisit untuk baca, tambah, dan ubah; seluruh nilai tetap memakai `PreparedStatement`.

### Batasan dan pelestarian data
- Database pengguna sudah memiliki `tanggal_transaksi` yang terisi dari `kegiatan.tanggal_kegiatan`; jangan menimpa atau menghitung ulang nilai historis tersebut.
- `bukti_foto_path` boleh `NULL`; tidak ada backfill atau penghapusan data/berkas lama secara otomatis.
- `data/schema.sql` hanya diselaraskan untuk instalasi baru; implementasi tidak menjalankan migrasi destruktif pada database aktual.

# Technical Design

### Implementasi saat ini
Aplikasi menggunakan Java 17, Swing, JDBC, dan MySQL Connector/J. `ItemAnggaran.java` adalah model bersama untuk rancangan dan realisasi; `AnggaranService.validasiItemAnggaran()` memvalidasi nilai item umum. `RealisasiDAO.java` sudah memakai `PreparedStatement` dan daftar kolom eksplisit, tetapi belum mengambil atau menyimpan tanggal transaksi maupun path foto. Form, tabel, pemilihan baris, serta aksi CRUD realisasi berada pada inner class `AnggaranSubTab` di `DetailAnggaranPanel.java`. `data/schema.sql` belum mencerminkan dua kolom yang sudah ditambahkan pada database aktual.

### Keputusan desain dan kontrak
- Pertahankan model bersama `ItemAnggaran` dan tambahkan `LocalDate tanggalTransaksi` serta `String buktiFotoPath` sebagai properti opsional yang dipakai khusus realisasi.
- Perluas `AnggaranService` untuk memvalidasi tanggal transaksi, memeriksa/mengolah file gambar, dan menyalin bukti ke `data/bukti-realisasi` dengan nama unik. Simpan lokasi relatif hasil salinan di `bukti_foto_path`; UI tetap memakai `RealisasiDAO` untuk operasi database.
- Pada update, path bukti lama dipertahankan jika tidak ada foto baru yang dipilih. Jika salinan baru sudah dibuat tetapi operasi database gagal, hapus salinan baru tersebut; jangan menghapus file lama sebelum update berhasil.
- Tabel hanya menambahkan aksi “Lihat Foto” untuk baris Realisasi; tombol membuka pratinjau gambar berskala dan menangani path kosong/file hilang dengan pesan yang jelas.
- Perbarui `RealisasiDAO.findByKegiatan`, `insert`, dan `update` agar menyebut `tanggal_transaksi` dan `bukti_foto_path` secara eksplisit serta memetakan DATE ke/dari `LocalDate`. Kolom data lama tetap dipertahankan; operasi delete tetap tidak menghapus foto otomatis.
- Selaraskan definisi tabel realisasi pada `data/schema.sql` untuk instalasi baru dan dokumentasikan bahwa backup perlu mencakup folder bukti. Tidak menjalankan perubahan skema pada database yang sudah dimigrasikan.

### Berkas yang terlibat
- Ubah: `src/rekapanggaran/model/ItemAnggaran.java`, `src/rekapanggaran/service/AnggaranService.java`, `src/rekapanggaran/dao/RealisasiDAO.java`, `src/rekapanggaran/ui/DetailAnggaranPanel.java`, `data/schema.sql`, dan `README.md`.

### Alur komponen
```mermaid
graph LR
DetailAnggaranPanel --> AnggaranService
DetailAnggaranPanel --> RealisasiDAO
AnggaranService --> BuktiFolder
RealisasiDAO --> MySQL
DetailAnggaranPanel --> ImagePreview
```

### Risiko dan mitigasi
- Path relatif bergantung pada lokasi kerja aplikasi; resolusikan terhadap direktori data aplikasi secara konsisten dan jelaskan bahwa folder bukti harus ikut dicadangkan bersama database.
- Data lama boleh memiliki `bukti_foto_path` kosong; jangan menganggap semua baris mempunyai gambar atau mencoba membuka path kosong.
- Batasi pemilihan ke format gambar yang dapat dibaca runtime dan tampilkan kegagalan baca/salin secara ramah tanpa menghilangkan data realisasi.

# Testing

### Validasi yang direncanakan
- Kompilasi dengan Java 17 dan periksa bahwa operasi baca/tambah/ubah realisasi menyertakan daftar kolom eksplisit serta binding parameter yang sesuai.
- Uji validasi tanggal transaksi valid, kosong, dan format tidak valid; pastikan validasi item rancangan yang sudah ada tidak berubah.
- Dengan database uji, verifikasi bahwa baris lama tetap menampilkan tanggal backfill-nya, `bukti_foto_path` null dapat dibaca, dan tambah/ubah menyimpan tanggal serta path yang benar.
- Verifikasi pemilihan foto menyalin file ke folder bukti, kegagalan simpan membersihkan salinan baru, update tanpa foto baru mempertahankan path lama, dan tombol tabel membuka pratinjau.
- Uji kasus path kosong, file sudah hilang/tidak dapat dibaca, serta format bukan gambar; jangan menjalankan operasi perubahan data pada database pengguna.

# Delivery Steps

### ✓ Step 1: Tambahkan properti realisasi, validasi service, dan persistensi JDBC
Model dan lapisan data realisasi membaca/menyimpan tanggal transaksi serta path bukti secara eksplisit tanpa mengubah data historis.
- Tambahkan `tanggalTransaksi` dan `buktiFotoPath` pada `ItemAnggaran`; gunakan hanya untuk jalur realisasi.
- Perluas `AnggaranService` untuk validasi tanggal, pemilihan jenis gambar yang didukung, dan penyalinan ke folder `data/bukti-realisasi` dengan nama file unik.
- Ubah query `RealisasiDAO` pada `findByKegiatan`, `insert`, dan `update` untuk memilih/menulis nama kolom secara eksplisit dan memetakan `DATE` ke `LocalDate`.
- Selaraskan `data/schema.sql` untuk instalasi baru dan dokumentasikan kebutuhan mencadangkan folder bukti di `README.md`; jangan jalankan migrasi pada database aktual.
- Uji validasi tanggal dan binding query menggunakan Java 17 serta database uji.

### ✓ Step 2: Tambahkan input tanggal, pemilihan foto, dan aksi lihat foto pada UI
Tab Realisasi dapat membuat/mengubah tanggal transaksi dan menampilkan pratinjau bukti dari setiap baris.
- Pada `DetailAnggaranPanel.AnggaranSubTab`, tampilkan field tanggal transaksi dengan tanggal hari ini sebagai default untuk entri baru dan isi kembali saat baris dipilih; tambahkan tanggal sebagai kolom tabel Realisasi.
- Tambahkan pemilih gambar dan tampilan nama/path pada form Realisasi; ketika menyimpan foto baru, salin melalui `AnggaranService`, simpan path lewat `RealisasiDAO`, dan pertahankan bukti lama jika tidak diganti.
- Tambahkan kolom aksi “Lihat Foto” per baris Realisasi yang membuka pratinjau berskala; tangani bukti kosong, file hilang, dan kegagalan pemuatan dengan pesan/status yang jelas.
- Pastikan tab Rencana tidak menampilkan atau mengirim properti realisasi; verifikasi alur tambah, edit, reset, dan buka pratinjau serta regresi CRUD rancangan.
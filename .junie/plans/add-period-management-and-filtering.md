---
sessionId: session-261206-002825-1xfm
---

# Requirements

### Tujuan
Tambahkan pengelolaan CRUD master `periode` dan hubungkan setiap kegiatan dengan `periode_id`, lalu gunakan periode terpilih sebagai konteks bersama untuk dashboard, daftar kegiatan, sidebar, dan ekspor.

### Perilaku yang disepakati
- Pilihan periode tersedia di frame utama dan berlaku sama untuk isi dashboard serta daftar event di sidebar.
- Saat aplikasi dibuka, pilih periode aktif yang rentang tanggalnya mencakup tanggal hari ini. Pengguna tetap dapat memilih periode lain, termasuk periode nonaktif, untuk melihat data historis.
- CRUD periode tersedia pada halaman master tersendiri untuk bendahara; batasan student agar hanya melihat dashboard dan dashboard event tetap berlaku.
- Form Kegiatan menampilkan periode terpilih pada frame utama sebagai textbox baca-saja; kegiatan baru memakai periode terpilih tersebut termasuk jika nonaktif. Kegiatan lama mempertahankan `periode_id` yang telah tersimpan.
- Validasi periode mewajibkan `tanggal_selesai >= tanggal_mulai`. Sesuai keputusan pengguna, tanggal kegiatan tidak harus berada di dalam rentang periode.
- Jika hapus periode ditolak karena masih dipakai kegiatan, tampilkan pesan yang menjelaskan bahwa periode tidak dapat dihapus selama masih digunakan.

### Batasan dan pelestarian data
- Jangan menghapus, mengisi ulang, atau menebak ulang `periode_id` yang sudah ada di database.
- Jangan mengubah struktur tabel anggaran yang sudah terhubung ke `kegiatan`.
- Untuk instalasi lama yang belum mempunyai periode atau pemetaan kegiatan, jangan lakukan backfill otomatis tanpa pemetaan yang disetujui.

# Technical Design

### Kondisi proyek saat ini
Aplikasi adalah Java 17 Swing/JDBC dengan MySQL Connector/J 8.3.0. `KegiatanDAO.java` menggunakan `PreparedStatement`, tetapi query dan operasi `insert`/`update` saat ini belum mengenal `periode_id`; `Kegiatan.java` juga belum menyimpan ID periode. `KegiatanPanel.java` menjadi form/CRUD kegiatan, sedangkan `MainFrame.java` memakai `CardLayout` dan membuat daftar event sidebar. `DashboardPanel.refreshData()` mengambil rekap dari `RekapDAO` tanpa filter periode dan ekspor Dashboard menggunakan daftar hasil tersebut. `data/schema.sql` yang ada belum mendefinisikan tabel `periode` atau relasi pada `kegiatan`; `pom.xml` menunjuk kode tes ke `tests`, namun saat ini direktori tes tidak ada.

### Keputusan dan alur
- Simpan `periodeId` terpilih sekali di `MainFrame`; muat periode melalui DAO, gunakan periode aktif yang mencakup hari ini sebagai default, dan kirim ID terpilih saat menyegarkan panel serta daftar sidebar. Semua periode tersedia untuk penelusuran histori.
- Tambahkan halaman master periode khusus, mengikuti navigasi `MainFrame`; student dapat memakai pilihan periode untuk transparansi tetapi tidak mendapat akses CRUD periode.
- Terapkan filter periode pada query sebelum data masuk ke Dashboard dan ekspor. Detail event yang dibuka dari sidebar tetap memakai identitas kegiatan yang dipilih, dan perubahan periode tidak boleh meninggalkan detail event yang berada di luar daftar periode terpilih.
- Selaraskan `data/schema.sql` dengan struktur final untuk instalasi baru dan jelaskan batas migrasi di `README.md`. Database pengguna yang sudah memiliki tabel/kolom/FK dipertahankan apa adanya; tidak ada reset atau backfill otomatis.

### Komponen dan kontrak
- Model baru `Periode` menyimpan `id`, `kodePeriode`, `namaPeriode`, `tanggalMulai`, `tanggalSelesai`, `statusAktif`, dan `keterangan`.
- `PeriodeDAO` menyediakan operasi daftar/cari, tambah, ubah, dan hapus dengan JDBC `PreparedStatement`; operasi tambah menggunakan ID hasil insert sesuai kebutuhan pemilihan record.
- Service validasi periode memeriksa field wajib dan urutan tanggal sebelum operasi DAO. Penolakan FK `ON DELETE RESTRICT` dipetakan UI ke pesan ramah pengguna, tanpa mengandalkan penghapusan cascade.
- Tambahkan `periodeId` pada `Kegiatan`; ubah query daftar agar memakai/join periode serta menerima `periodeId` untuk filter. `insert` dan `update` menulis `periode_id` secara eksplisit.
- Ubah query `RekapDAO` agar total gabungan, rekap per kegiatan, dan kategori hanya menghitung kegiatan dengan `periode_id` terpilih. `DashboardPanel` memakai hasil terfilter itu untuk tabel, grafik, dan kedua format ekspornya.

### File yang terlibat
- Baru: `src/rekapanggaran/model/Periode.java`, `src/rekapanggaran/dao/PeriodeDAO.java`, service validasi periode, dan `src/rekapanggaran/ui/PeriodePanel.java`.
- Ubah: `src/rekapanggaran/model/Kegiatan.java`, `src/rekapanggaran/dao/KegiatanDAO.java`, `src/rekapanggaran/dao/RekapDAO.java`, `src/rekapanggaran/ui/KegiatanPanel.java`, `src/rekapanggaran/ui/DashboardPanel.java`, `src/rekapanggaran/ui/MainFrame.java`, `data/schema.sql`, dan `README.md`.

### Alur komponen
```mermaid
graph LR
MainFrame --> PeriodeDAO
MainFrame --> DashboardPanel
MainFrame --> KegiatanPanel
MainFrame --> SidebarEventList
PeriodePanel --> PeriodeDAO
DashboardPanel --> RekapDAO
KegiatanPanel --> KegiatanDAO
SidebarEventList --> KegiatanDAO
DashboardPanel --> LaporanEksporService
PeriodeDAO --> MySQL
RekapDAO --> MySQL
KegiatanDAO --> MySQL
```

### Risiko
- `schema.sql` adalah definisi instalasi baru dan `CREATE TABLE IF NOT EXISTS` tidak memigrasikan tabel lama. Instruksi harus membedakan database yang telah memiliki `periode_id` dari instalasi lama yang memerlukan pemetaan eksplisit.
- Penolakan hapus periode harus tetap ditangani dari exception FK database, agar pesan pengguna tetap benar meskipun terjadi perubahan data bersamaan.

# Testing

### Validasi yang direncanakan
- Kompilasi source memakai Java 17 dan periksa semua pemanggilan query lama agar selalu memberi konteks `periodeId` yang sesuai.
- Uji validasi periode untuk tanggal akhir sama dengan tanggal mulai, lebih awal dari tanggal mulai, serta form dengan field wajib kosong.
- Dengan database uji/disposable, verifikasi tambah/ubah/hapus periode, penolakan hapus periode yang masih direferensikan kegiatan, dan bahwa ID relasi kegiatan yang sudah ada tidak berubah.
- Periksa bahwa periode awal yang mencakup hari ini dipilih, pilihan periode lain mengubah daftar sidebar dan angka Dashboard, serta ekspor Word/Excel memuat data dari periode yang sama.
- Tidak membuat ulang folder tes secara otomatis; uji database hanya dijalankan pada database uji, bukan dengan operasi CRUD destruktif pada database pengguna.

# Delivery Steps

### ✓ Step 1: Tambahkan model, validasi, dan DAO periode serta selaraskan skema
Lapisan data periode menyediakan CRUD JDBC dan aturan tanggal tanpa menyentuh pemetaan kegiatan yang sudah ada.
- Tambahkan model `Periode`, DAO dengan `PreparedStatement` untuk daftar/tambah/ubah/hapus, dan service validasi field wajib serta `tanggal_selesai >= tanggal_mulai`.
- Pastikan operasi delete mempertahankan perilaku FK `ON DELETE RESTRICT`; jangan melakukan cascade atau mengubah ID periode kegiatan.
- Perbarui `data/schema.sql` untuk struktur final pada instalasi baru dan `README.md` untuk membedakan skema baru dari database pengguna yang sudah dimigrasikan.
- Verifikasi kompilasi Java 17 dan tinjau seluruh operasi SQL serta penanganan ID hasil insert.

### ✓ Step 2: Bangun halaman CRUD periode dan kontrol pilihan periode bersama
Bendahara dapat mengelola master periode, sementara satu pilihan periode bersama mengontrol konteks aplikasi.
- Buat `PeriodePanel` untuk menampilkan dan mengelola field master periode serta validasi tanggal sebelum simpan.
- Tangani kegagalan hapus akibat FK dengan pesan yang menyebut bahwa periode masih dipakai kegiatan.
- Integrasikan halaman master ke navigasi `MainFrame`; sembunyikan akses CRUD tersebut dari student.
- Sediakan pilihan semua periode untuk penelusuran, pilih periode aktif yang mencakup tanggal hari ini saat pembukaan, dan teruskan perubahan pilihan ke panel/sidebar terkait.

### ✓ Step 3: Hubungkan kegiatan secara eksplisit ke periode terpilih
Form dan query kegiatan menyimpan serta menampilkan `periode_id` tanpa menimpa relasi data lama; form memakai periode global.
- Tambahkan `periodeId` pada model `Kegiatan`; ubah `KegiatanDAO` untuk membaca dan memfilter berdasarkan periode serta menulis ID pada insert/update melalui `PreparedStatement`.
- Tampilkan periode global sebagai textbox baca-saja pada `KegiatanPanel`; kegiatan baru dan perubahan memakai periode terpilih termasuk jika nonaktif.
- Terapkan periode terpilih yang sama pada tabel kegiatan dan daftar event sidebar di `MainFrame` untuk bendahara maupun student.
- Jangan membatasi `tanggal_kegiatan` ke rentang periode, sesuai keputusan pengguna; verifikasi perubahan periode tidak menghilangkan/menulis ulang relasi record lama.

### ✓ Step 4: Terapkan filter periode pada dashboard dan laporan ekspor
Semua angka dan laporan Dashboard utama merepresentasikan periode yang sedang dipilih.
- Tambahkan parameter periode pada query total gabungan, rekap kegiatan, dan anggaran kategori di `RekapDAO`.
- Ubah `DashboardPanel` agar refresh tabel, kartu total, dan grafik menggunakan periode dari `MainFrame`.
- Pastikan ekspor Word/Excel menerima data yang sama dengan Dashboard terfilter, dan perubahan pilihan periode menyegarkan dashboard serta sidebar secara konsisten.
- Verifikasi dengan database uji bahwa dua periode menghasilkan rekap terpisah, periode historis/nonaktif tetap dapat dibuka, dan hapus periode terpakai menampilkan pesan ramah tanpa menghapus data.

### ✓ Step 5: Sinkronkan periode pada form Kegiatan dengan pilihan frame utama
Form Kegiatan tidak lagi menyediakan dropdown periode terpisah; textbox-nya mencerminkan pilihan global dan kegiatan baru menyimpan periode tersebut.
- Ganti selector periode lokal dengan textbox baca-saja yang menampilkan nama, kode, dan status periode terpilih pada frame utama.
- Teruskan objek/periode terpilih dari `MainFrame` ke `KegiatanPanel` setiap kali pilihan global berubah.
- Pastikan tambah dan ubah kegiatan memakai `periode_id` yang tampil, termasuk untuk periode nonaktif, tanpa mengubah relasi kegiatan yang sudah ada saat periode global berubah.
- Verifikasi kompilasi Java 17 dan periksa alur sinkronisasi pilihan, tambah, serta ubah kegiatan.
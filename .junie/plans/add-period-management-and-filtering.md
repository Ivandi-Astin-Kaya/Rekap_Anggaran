---
sessionId: session-261206-002825-1xfm
---

# Requirements

### Tujuan
Ubah perilaku backup Harian agar startup hanya membuat ZIP jika belum ada arsip valid untuk tanggal lokal hari ini, sedangkan penutupan normal selalu memperbarui ZIP tanggal itu dengan snapshot terbaru. Pertahankan satu ZIP Harian per tanggal, snapshot berkala 30 menit, arsip Bulanan, dan dokumentasikan kapan waktu snapshot berubah.

### Perilaku yang disepakati
- Saat startup setelah database siap, periksa ZIP Harian valid untuk tanggal lokal hari ini. Buat snapshot awal hanya jika arsip belum ada; jika sudah ada, jangan menulis ulang ZIP atau mengubah waktu pembaruannya ketika aplikasi dibuka kembali pada hari yang sama.
- Selama aplikasi aktif, snapshot berkala setiap 30 menit tetap memperbarui ZIP Harian kanonis sebagai perlindungan jika aplikasi/perangkat berhenti paksa. Saat penutupan normal, selalu ambil snapshot terbaru dan perbarui ZIP Harian hari itu; waktu pada manifest/riwayat mencerminkan snapshot penutupan. Jika proses penggantian gagal/terputus, pertahankan ZIP valid sebelumnya.
- Setiap tanggal hanya memiliki satu file ZIP Harian. Tulis snapshot baru ke berkas sementara, verifikasi lengkap, lalu ganti arsip lama secara atomik; tidak membuat versi ZIP tambahan untuk jam berbeda.
- Untuk setiap bulan kalender, ZIP Bulanan mengambil isi dari snapshot Harian valid paling baru yang tersedia pada bulan itu. Contoh: jika riwayat Harian bulan tersebut berisi tanggal 15, 18, dan 20, ZIP Bulanan bersumber dari snapshot tanggal 20. Saat snapshot Harian yang lebih baru tersedia atau snapshot pada tanggal sumber diperbarui, perbarui ZIP Bulanan yang sama secara atomik; jangan membuat ZIP Bulanan tambahan untuk bulan itu. Simpan waktu sumber terbaru di `sourceSnapshotAt` pada manifest dan tampilkan dengan jelas sebagai “Sumber Harian” di riwayat.
- Terapkan retensi maksimal 14 ZIP Harian (satu per tanggal) dan 12 ZIP Bulanan (satu per bulan), tanpa menghapus kategori yang lain. Pembersihan dilakukan setelah arsip pengganti/salinan baru berhasil diverifikasi.
- Saat penutupan normal, tahan proses keluar sampai backup selesai. Jika gagal, pertahankan backup terdahulu dan tawarkan coba lagi, batalkan penutupan, atau keluar dengan sadar tanpa backup terbaru. Penutupan melalui `Sign out` yang hanya kembali ke login tidak dianggap keluar aplikasi.
- Mati paksa, kehilangan daya, crash, atau penghentian proses tidak dapat menjalankan backup penutup. Snapshot berkala 30 menit dan publikasi atomik mengurangi kehilangan serta melindungi ZIP valid terakhir, tetapi tidak menjamin data setelah snapshot terakhir tersimpan. Hanya data yang sudah tersimpan/di-commit ke MySQL yang dapat masuk dump; input form yang belum disimpan tidak otomatis masuk backup.
- Menu Backup, riwayat, dan `Simpan Salinan ZIP` tetap tersedia untuk Bendahara; fitur restore tetap di luar cakupan. README harus menjelaskan isi ZIP, jadwal, penggantian satu ZIP per tanggal, cara memeriksa hasil, retensi, kegagalan, batas mati paksa, serta rekomendasi salinan terpisah/UPS.

### Di luar cakupan
- Tidak menambahkan restore, audit log perubahan transaksi, scheduler OS, atau layanan cloud.
- Tidak menjanjikan pembuatan backup ketika perangkat mati, aplikasi crash, MySQL tidak dapat dijangkau, atau penyimpanan tidak tersedia.

# Technical Design

### Kondisi implementasi saat ini
Proyek menggunakan Java 17, Swing, JDBC/MySQL, dan JUnit 5. `Main.java` menginisialisasi MySQL lalu memulai `BackupScheduler`; scheduler memicu backup Harian dan Bulanan saat startup, lalu mengulang setiap 30 menit dalam executor daemon. `BackupService.createBackup()` membangun ZIP berisi dump SQL JDBC, foto bukti, dan manifest, menulis `.part`, memverifikasi arsip, lalu memakai pemindahan atomik; nama ZIP Harian kanonis per tanggal membuat setiap pemanggilan menimpa arsip hari itu. Jalur startup hanya membuat ZIP Harian jika belum ada arsip valid; refresh berkala/penutupan mengganti arsip Harian yang ada. ZIP Bulanan saat ini disalin dari snapshot Harian valid tertua pada bulan itu dan tidak dibuat ulang setelah tersedia. `BackupEntry` dan manifest sudah mendukung `sourceSnapshotAt`, sedangkan `BackupPanel` menampilkan kolom “Sumber Harian” untuk Bulanan. `MainFrame` memakai `DO_NOTHING_ON_CLOSE`, menjalankan backup Harian melalui `SwingWorker`, dan menunggu hasil sebelum keluar; `Sign out` tetap hanya kembali ke login. Tes scheduler/service tersedia pada `tests/rekapanggaran/service/`, termasuk clock dan executor terkontrol.

### Keputusan teknis dan alur
- Tambahkan jalur eksplisit pada `BackupService` untuk operasi `createIfMissing` saat startup dan `refresh` untuk snapshot 30-menit/penutupan. `createIfMissing` hanya melewati arsip Harian hari ini jika status dan manifest/CRC-nya valid; jika belum ada atau rusak, bangun snapshot awal. Refresh tetap menulis `.part` unik, verifikasi dump/foto/manifest/CRC, lalu mengganti ZIP tanggal lokal yang sama secara atomik agar satu ZIP kanonis dipertahankan.
- Ubah `BackupScheduler` agar catch-up startup menggunakan `createIfMissing`, bukan refresh. Interval 30 menit tetap menggunakan refresh untuk mengurangi jendela kehilangan saat force shutdown; saat aplikasi dibuka kembali pada hari yang sama, startup tidak mengubah waktu ZIP yang sudah valid. Kegagalan dicatat dan tidak menghentikan jadwal berikutnya.
- Ubah pemilihan sumber Bulanan menjadi snapshot Harian valid terbaru pada bulan kalender yang sama (urutkan berdasarkan waktu `createdAt` di manifest, dengan path sebagai tie-breaker deterministik). Jika belum ada ZIP Bulanan, buat dari sumber terbaru; jika sudah ada, bandingkan `sourceSnapshotAt` dengan waktu sumber terbaru dan perbarui ZIP Bulanan yang sama hanya ketika sumbernya lebih baru. Jangan mengganti arsip Bulanan valid dengan sumber yang lebih lama jika snapshot terbaru tidak tersedia/gagal. Tulis ke file sementara, verifikasi, lalu ganti atomik agar arsip lama tetap aman jika proses gagal.
- Pertahankan alur close di `MainFrame` (`DO_NOTHING_ON_CLOSE` + `SwingWorker`): penutupan normal memperbarui ZIP Harian, lalu menyelaraskan ZIP Bulanan dengan sumber Harian terbaru bulan itu sebelum keluar. Jika tahap backup gagal, arsip valid lama tetap ada dan pengguna dapat retry, membatalkan penutupan, atau keluar dengan sadar tanpa snapshot terbaru. `Sign out` tidak memicu backup close.
- Perbarui `BackupPanel` dan `README.md` agar membedakan startup yang hanya membuat arsip awal bila belum ada, refresh berkala, dan pembaruan terakhir saat close; jelaskan bahwa timestamp Harian mencerminkan snapshot terbaru yang berhasil, sementara startup kedua di tanggal sama tidak mengubahnya. Riwayat Bulanan harus menunjukkan tanggal/waktu sumber Harian paling baru dan dapat diperbarui setelah setiap snapshot Harian yang lebih baru berhasil.

### Komponen dan berkas
- Ubah `src/rekapanggaran/service/BackupService.java` untuk memisahkan buat-awal-if-absent dari refresh ZIP Harian kanonis, serta memilih/memperbarui sumber ZIP Bulanan dari snapshot Harian valid terbaru tanpa membuat lebih dari satu ZIP per bulan.
- Ubah `src/rekapanggaran/service/BackupScheduler.java` agar startup hanya membuat arsip Harian hari ini jika belum ada yang valid; setelah setiap snapshot Harian baru/refresh berhasil, sinkronkan ZIP Bulanan supaya memakai sumber Harian terbaru bulan itu. Pertahankan interval 30 menit.
- Pastikan `src/rekapanggaran/ui/MainFrame.java` selalu melakukan refresh pada penutupan normal dan menampilkan timestamp dari hasil snapshot penutup; jangan ubah alur `Sign out`.
- Ubah `src/rekapanggaran/ui/BackupPanel.java` dan `README.md` untuk menerangkan perbedaan startup, interval, close, dan bahwa kolom “Sumber Harian” Bulanan menunjuk snapshot Harian terbaru yang tersedia; manifest mencatat waktu sumber tersebut.
- Perluas `tests/rekapanggaran/service/BackupServiceTest.java` serta `BackupSchedulerTest.java` dengan clock dan filesystem sementara; tanpa dependency baru.

### Alur komponen
```mermaid
graph LR
Main --> BackupScheduler
BackupScheduler --> BackupService
MainFrame --> CloseWorker
CloseWorker --> BackupService
BackupService --> MySQL
BackupService --> EvidenceFolder
BackupService --> DailyTempZIP
DailyTempZIP --> Verify
Verify --> AtomicReplace
DailyTempZIP --> MonthlyZIP
BackupPanel --> ZIPHistory
```

### Risiko dan mitigasi
- Startup harus memvalidasi arsip saat ini sebelum memutuskan skip; ZIP rusak/tidak valid tidak boleh dianggap sebagai backup awal yang sudah tersedia.
- Sistem operasi tidak menjamin callback Java berjalan saat kehilangan listrik atau force shutdown. Snapshot 30 menit, arsip valid terakhir, UPS, dan salinan pada media berbeda mengurangi dampak tetapi bukan jaminan tanpa kehilangan data.
- Penggantian ZIP harus terserialisasi dan atomik. Bila verifikasi/atomic move gagal, pertahankan ZIP valid lama dan laporkan kegagalan.
- ZIP Bulanan merepresentasikan snapshot Harian valid terbaru yang tersedia, bukan otomatis kondisi akhir bulan; perbarui arsip yang sama hanya jika sumber terbaru berubah dan pertahankan `sourceSnapshotAt` agar pengguna dapat mengenali tanggal/waktu data.
- Perubahan yang belum tersimpan/di-commit ke MySQL tidak termasuk ZIP.

# Testing

### Validasi yang direncanakan
- Tes `BackupService`: jika ZIP Harian valid hari ini sudah ada, operasi startup-if-absent mengembalikan arsip tanpa mengubah isi, waktu manifest, atau waktu modifikasi; jika belum ada/tidak valid, buat snapshot awal.
- Tes refresh: snapshot interval dan snapshot close pada tanggal sama memperbarui satu ZIP kanonis, manifest mencatat waktu terbaru, dan kegagalan serializer/verifikasi/atomic move mempertahankan arsip valid sebelumnya.
- Tes scheduler dengan `Clock` terkendali: startup pada hari baru membuat snapshot, startup kedua di tanggal sama tidak menulis ulang arsip, interval 30 menit tetap melakukan refresh, dan error tidak menghentikan jadwal berikutnya.
- Tes alur close: permintaan close menunggu worker dan selalu meminta refresh; keberhasilan memperbarui timestamp/konten sebelum keluar, kegagalan mempertahankan arsip lama dan menawarkan pilihan yang ada, sedangkan `Sign out` tidak memicu snapshot close.
- Uji bahwa pilihan sumber Bulanan memakai Harian terbaru: misalnya sumber tanggal 20 dipilih dari tanggal 15, 18, 20; sumber/waktu baru memperbarui satu ZIP Bulanan yang sama, sumber tidak lebih baru tidak memicu penulisan ulang, dan `sourceSnapshotAt` di manifest/riwayat sesuai. Pastikan juga retensi 14/12 dan publikasi atomik tidak regresi.
- Perbarui README/UI supaya jelas bahwa buka ulang pada hari yang sama tidak langsung mengubah ZIP; interval 30 menit mungkin memperbaruinya selama aplikasi terbuka, dan close normal menyimpan snapshot final. Jalankan kompilasi/tes; integrasi MySQL hanya pada lingkungan uji.

# Delivery Steps

### ✓ Step 1: Perbarui ZIP Bulanan dari snapshot Harian terbaru
`BackupService` memilih snapshot Harian valid terbaru per bulan kalender dan memperbarui satu ZIP Bulanan kanonis hanya jika sumbernya lebih baru.
- Urutkan snapshot berdasarkan timestamp `createdAt` dalam manifest dan pilih yang paling baru di bulan yang sama; tanggal 20 menang atas tanggal 18 dan 15.
- Bandingkan `sourceSnapshotAt` yang tercatat pada ZIP Bulanan dengan snapshot terpilih; jangan menulis ulang jika sumber belum berubah atau mengganti sumber lebih baru dengan yang lebih lama.
- Publikasikan pembaruan melalui `.part`, verifikasi isi dan manifest, lalu ganti atomik; pertahankan arsip lama bila pembaruan gagal.
- Uji pemilihan sumber terbaru, penggantian arsip Bulanan yang sama, sinkronisasi `sourceSnapshotAt`, dan hanya satu ZIP per bulan.

### ✓ Step 2: Sinkronkan sumber Bulanan pada startup, interval, dan penutupan normal
Setiap snapshot Harian yang berhasil diikuti penyelarasan ZIP Bulanan agar sumbernya selalu menjadi snapshot Harian valid paling baru yang tersedia pada bulan berjalan.
- Pertahankan startup-if-absent Harian dan refresh Harian setiap 30 menit; setelah operasi Harian berhasil, jalankan sinkronisasi Bulanan.
- Pastikan `MainFrame` memperbarui Harian lalu Bulanan saat close, menunggu verifikasi, dan hanya keluar setelah sukses atau pilihan pengguna saat gagal.
- Verifikasi reopen di hari yang sama tidak mengubah Harian valid seketika, tetapi sumber Bulanan mengikuti snapshot Harian yang lebih baru; `Sign out` tetap tidak menjalankan backup close.

### ✓ Step 3: Selaraskan riwayat, dokumentasi, dan regresi backup
Riwayat Bulanan menampilkan tanggal/waktu snapshot Harian terbaru yang disalin, dan dokumentasi menjelaskan pembaruan arsip Bulanan yang sama.
- Pastikan `BackupPanel` menampilkan `sourceSnapshotAt` pada kolom “Sumber Harian” dan `README.md` menjelaskan bahwa dari snapshot tanggal 15, 18, dan 20, sumber Bulanan menjadi tanggal 20.
- Jalankan tes service/scheduler terkait serta kompilasi; pastikan satu ZIP per bulan, retensi 14/12, status arsip, dan keamanan replace atomik tetap konsisten.
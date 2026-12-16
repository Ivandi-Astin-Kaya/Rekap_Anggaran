---
sessionId: session-261206-002825-1xfm
---

# Requirements

### Tujuan
Amankan perhitungan persentase realisasi terhadap RAB agar tidak membagi dengan nilai RAB null, nol, atau negatif, dan agar pembagian desimal berulang selalu menghasilkan pembulatan yang ditentukan tanpa `ArithmeticException`.

### Perilaku yang diharapkan
- Jika Total RAB null atau `<= 0`, perlakukan persentase sebagai `0`; UI menampilkan `0% dari RAB` dan laporan ekspor menampilkan `0,00%` sesuai presisi format yang ada.
- Jika Total RAB positif, hitung `(Total Realisasi * 100) / Total RAB` dengan scale eksplisit dan `RoundingMode.HALF_UP`.
- Nilai realisasi null diperlakukan sebagai nol agar formatter tidak gagal.
- Pertahankan presisi tampilan saat ini: satu angka desimal pada dashboard dan detail event, dua angka desimal pada Word/Excel.
- Tinjau semua pembagian persentase dalam proyek. Perhitungan komposisi kategori pada `PieChartPanel` bukan persentase realisasi terhadap RAB; pertahankan hanya bila pembagi positif serta scale dan rounding-nya tetap aman.

### Cakupan
- Perbarui kalkulasi bersama, pemanggil UI, dan ekspor laporan.
- Tambahkan tes unit untuk RAB nol/null/negatif serta rasio berulang seperti realisasi 1 dengan RAB 3.
- Tidak mengubah query, data database, atau format nominal/ekspor selain perilaku persentase yang aman dan konsisten.

# Technical Design

### Kondisi implementasi saat ini
Proyek menggunakan Java 17, Swing, dan JUnit 5; `FormatUtil.java` saat ini menangani format Rupiah/angka tetapi belum menyediakan kalkulasi persentase. `DashboardPanel.formatPersentaseRealisasi()` dan `DetailAnggaranPanel.formatPersentaseRealisasi()` masing-masing membagi dengan scale 1 dan `HALF_UP`, tetapi hanya menangani RAB yang sama dengan nol dan dapat gagal untuk null/negatif. `LaporanEksporService.formatPersentase()` menangani null dan nol, memakai scale 2 serta `HALF_UP`, tetapi belum memperlakukan RAB negatif sebagai tidak valid. Ketiga pemanggil memiliki aturan perhitungan duplikat. `PieChartPanel` menghitung bagian tiap kategori dari jumlah RAB positif; sudah menyaring baris positif, memeriksa jumlah total, serta memakai scale dan `RoundingMode` eksplisit. Tes berada di `tests/rekapanggaran/service/` dengan JUnit 5; Maven mengarahkan `testSourceDirectory` ke `tests`.

### Keputusan teknis
Tambahkan metode kalkulasi bersama pada `FormatUtil`, misalnya `persentaseRealisasi(BigDecimal realisasi, BigDecimal rencana, int scale)`. Metode menormalisasi realisasi null menjadi nol, mengembalikan nol saat RAB null atau `signum() <= 0`, dan selain itu menghitung dengan `multiply(100).divide(rencana, scale, RoundingMode.HALF_UP)`. UI dan ekspor tetap bertanggung jawab atas format string/presisi presentasi, tetapi tidak mengulang aturan pembagian atau validasi denominator.

### Komponen dan berkas
- Ubah `src/rekapanggaran/service/FormatUtil.java` dengan kalkulasi persentase terpusat.
- Ubah `src/rekapanggaran/ui/DashboardPanel.java`, `src/rekapanggaran/ui/DetailAnggaranPanel.java`, dan `src/rekapanggaran/service/LaporanEksporService.java` agar menggunakan metode bersama sambil mempertahankan format lokal masing-masing.
- Tambahkan `tests/rekapanggaran/service/FormatUtilTest.java` untuk validasi nilai batas dan pembulatan.
- Audit `src/rekapanggaran/ui/PieChartPanel.java`; tidak perlu mengubah kalkulasi proporsi kategori jika pemeriksaan total positif dan penggunaan scale/rounding tetap memenuhi keamanan.

### Alur komponen
```mermaid
graph LR
DashboardPanel --> FormatUtil
DetailAnggaranPanel --> FormatUtil
LaporanEksporService --> FormatUtil
FormatUtil --> BigDecimal
FormatUtilTest --> FormatUtil
```

### Risiko
- Jangan menyamakan persentase komposisi kategori pada pie chart dengan persentase realisasi terhadap RAB; keduanya memiliki pembagi dan makna berbeda.
- Pertahankan skala presentasi yang sudah dipakai agar perbaikan keamanan aritmetika tidak mengubah format laporan yang tidak diminta.

# Testing

### Validasi yang direncanakan
- Tes `FormatUtil.persentaseRealisasi` untuk RAB nol, null, dan negatif: hasil harus nol tanpa exception.
- Tes realisasi null dengan RAB positif: hasil nol.
- Tes realisasi 1 dan RAB 3: hasil sesuai skala dan `HALF_UP` (33,3 pada skala 1 dan 33,33 pada skala 2), tanpa `ArithmeticException`.
- Tes nilai pembagian tepat untuk memastikan hasil normal tetap benar.
- Kompilasi source serta jalankan tes JUnit; inspeksi ulang semua pemanggilan `.divide(...)` agar setiap pembagian menggunakan scale dan rounding eksplisit atau memiliki pembagi positif yang terjamin.

# Delivery Steps

### ✓ Step 1: Pusatkan kalkulasi persentase realisasi di FormatUtil
`FormatUtil` menyediakan kalkulasi persentase aman untuk nilai null, RAB nonpositif, dan pembagian desimal berulang.
- Tambahkan metode kalkulasi yang menerima realisasi, RAB, dan scale; normalisasi realisasi null menjadi nol.
- Kembalikan nol jika RAB null atau `<= 0`; untuk RAB positif gunakan `divide(rencana, scale, RoundingMode.HALF_UP)`.
- Tambahkan `FormatUtilTest` dengan kasus denominator nol/null/negatif, realisasi null, hasil tepat, dan 1/3 pada scale 1 serta 2.

### ✓ Step 2: Gunakan kalkulasi bersama pada UI dan ekspor
Dashboard utama, dashboard event, dan laporan DOCX/XLSX memakai aturan pembagian yang sama tanpa mengubah presisi tampilannya.
- Ganti kalkulasi duplikat di `DashboardPanel`, `DetailAnggaranPanel`, dan `LaporanEksporService` dengan metode `FormatUtil`.
- Pertahankan format UI `0% dari RAB` untuk nilai nol dan format ekspor dua desimal (`0,00%`); pertahankan pembulatan satu desimal pada UI dan dua desimal pada ekspor.
- Audit `PieChartPanel` dan seluruh `.divide(...)` lain; pertahankan rumus kategori yang terpisah bila pembagi positif sudah dijamin dan scale/rounding dinyatakan.
- Jalankan tes JUnit dan kompilasi Java 17; tinjau hasil format dan pastikan tidak ada perhitungan persentase realisasi tersisa yang membagi tanpa pengaman.
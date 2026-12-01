package rekapanggaran.service;

import rekapanggaran.model.ItemAnggaran;
import rekapanggaran.model.Kegiatan;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public class AnggaranService {

    public static Kegiatan validasiKegiatan(String nama, String tanggalStr, String keterangan) {
        if (nama == null || nama.trim().isEmpty()) {
            throw new IllegalArgumentException("Nama kegiatan wajib diisi.");
        }
        if (tanggalStr == null || tanggalStr.trim().isEmpty()) {
            throw new IllegalArgumentException("Tanggal kegiatan wajib diisi (format YYYY-MM-DD).");
        }
        LocalDate tanggal;
        try {
            tanggal = LocalDate.parse(tanggalStr.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Format tanggal tidak valid. Gunakan format YYYY-MM-DD (contoh: 2026-12-15).");
        }

        Kegiatan k = new Kegiatan();
        k.setNamaKegiatan(nama.trim());
        k.setTanggalKegiatan(tanggal);
        k.setKeterangan(keterangan != null ? keterangan.trim() : "");
        return k;
    }

    public static BigDecimal hitungJumlah(BigDecimal volume, BigDecimal hargaSatuan) {
        if (volume == null || hargaSatuan == null) {
            return BigDecimal.ZERO;
        }
        return volume.multiply(hargaSatuan).setScale(2, RoundingMode.HALF_UP);
    }

    public static ItemAnggaran validasiItemAnggaran(
            int kegiatanId,
            String kategoriBiaya,
            String volumeStr,
            String unit,
            String hargaSatuanStr,
            String satuan,
            String keterangan
    ) {
        if (kategoriBiaya == null || kategoriBiaya.trim().isEmpty()) {
            throw new IllegalArgumentException("Kategori biaya wajib diisi atau dipilih.");
        }
        if (volumeStr == null || volumeStr.trim().isEmpty()) {
            throw new IllegalArgumentException("Volume wajib diisi.");
        }
        BigDecimal volume;
        try {
            volume = new BigDecimal(volumeStr.trim().replace(",", "."));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Volume harus berupa angka yang valid.");
        }
        if (volume.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Volume harus lebih besar dari 0.");
        }

        if (unit == null || unit.trim().isEmpty()) {
            throw new IllegalArgumentException("Unit satuan barang/jasa wajib diisi (contoh: pcs, box, paket).");
        }

        if (hargaSatuanStr == null || hargaSatuanStr.trim().isEmpty()) {
            throw new IllegalArgumentException("Harga satuan wajib diisi.");
        }
        BigDecimal hargaSatuan;
        try {
            hargaSatuan = new BigDecimal(hargaSatuanStr.trim().replace(",", "."));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Harga satuan harus berupa angka yang valid.");
        }
        if (hargaSatuan.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Harga satuan tidak boleh bernilai negatif.");
        }

        String satuanClean = (satuan == null || satuan.trim().isEmpty()) ? "Rp" : satuan.trim();
        BigDecimal jumlah = hitungJumlah(volume, hargaSatuan);

        ItemAnggaran item = new ItemAnggaran();
        item.setKegiatanId(kegiatanId);
        item.setKategoriBiaya(kategoriBiaya.trim());
        item.setVolume(volume);
        item.setUnit(unit.trim());
        item.setHargaSatuan(hargaSatuan);
        item.setSatuan(satuanClean);
        item.setJumlah(jumlah);
        item.setKeterangan(keterangan != null ? keterangan.trim() : "");
        return item;
    }
}

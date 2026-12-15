package rekapanggaran.service;

import rekapanggaran.model.Periode;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public class PeriodeService {

    public static Periode validasiPeriode(String kode, String nama, String tanggalMulaiStr,
                                          String tanggalSelesaiStr, boolean statusAktif, String keterangan) {
        if (kode == null || kode.trim().isEmpty()) {
            throw new IllegalArgumentException("Kode periode wajib diisi.");
        }
        if (nama == null || nama.trim().isEmpty()) {
            throw new IllegalArgumentException("Nama periode wajib diisi.");
        }
        LocalDate tanggalMulai = parseTanggal(tanggalMulaiStr, "Tanggal mulai");
        LocalDate tanggalSelesai = parseTanggal(tanggalSelesaiStr, "Tanggal selesai");
        if (tanggalSelesai.isBefore(tanggalMulai)) {
            throw new IllegalArgumentException("Tanggal selesai tidak boleh lebih awal dari tanggal mulai.");
        }

        Periode periode = new Periode();
        periode.setKodePeriode(kode.trim());
        periode.setNamaPeriode(nama.trim());
        periode.setTanggalMulai(tanggalMulai);
        periode.setTanggalSelesai(tanggalSelesai);
        periode.setStatusAktif(statusAktif);
        periode.setKeterangan(keterangan == null || keterangan.isBlank() ? null : keterangan.trim());
        return periode;
    }

    private static LocalDate parseTanggal(String tanggalStr, String label) {
        if (tanggalStr == null || tanggalStr.trim().isEmpty()) {
            throw new IllegalArgumentException(label + " wajib diisi (format YYYY-MM-DD).");
        }
        try {
            return LocalDate.parse(tanggalStr.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(label + " tidak valid. Gunakan format YYYY-MM-DD.");
        }
    }
}
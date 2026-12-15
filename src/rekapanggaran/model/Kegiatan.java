package rekapanggaran.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Kegiatan {
    private int id;
    private String namaKegiatan;
    private LocalDate tanggalKegiatan;
    private String keterangan;
    private int periodeId;
    private BigDecimal totalRencana = BigDecimal.ZERO;
    private BigDecimal totalRealisasi = BigDecimal.ZERO;

    public Kegiatan() {
    }

    public Kegiatan(int id, String namaKegiatan, LocalDate tanggalKegiatan, String keterangan) {
        this.id = id;
        this.namaKegiatan = namaKegiatan;
        this.tanggalKegiatan = tanggalKegiatan;
        this.keterangan = keterangan;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getNamaKegiatan() {
        return namaKegiatan;
    }

    public void setNamaKegiatan(String namaKegiatan) {
        this.namaKegiatan = namaKegiatan;
    }

    public LocalDate getTanggalKegiatan() {
        return tanggalKegiatan;
    }

    public void setTanggalKegiatan(LocalDate tanggalKegiatan) {
        this.tanggalKegiatan = tanggalKegiatan;
    }

    public String getKeterangan() {
        return keterangan;
    }

    public void setKeterangan(String keterangan) {
        this.keterangan = keterangan;
    }

    public int getPeriodeId() {
        return periodeId;
    }

    public void setPeriodeId(int periodeId) {
        this.periodeId = periodeId;
    }

    public BigDecimal getTotalRencana() {
        return totalRencana;
    }

    public void setTotalRencana(BigDecimal totalRencana) {
        this.totalRencana = totalRencana != null ? totalRencana : BigDecimal.ZERO;
    }

    public BigDecimal getTotalRealisasi() {
        return totalRealisasi;
    }

    public void setTotalRealisasi(BigDecimal totalRealisasi) {
        this.totalRealisasi = totalRealisasi != null ? totalRealisasi : BigDecimal.ZERO;
    }

    public BigDecimal getSelisih() {
        return getTotalRencana().subtract(getTotalRealisasi());
    }

    @Override
    public String toString() {
        return namaKegiatan + " (" + tanggalKegiatan + ")";
    }
}

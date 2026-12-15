package rekapanggaran.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public class ItemAnggaran {
    private int id;
    private int kegiatanId;
    private String namaKegiatan;
    private String kategoriBiaya;
    private BigDecimal volume;
    private String unit;
    private BigDecimal hargaSatuan;
    private String satuan;
    private BigDecimal jumlah;
    private String keterangan;
    private LocalDate tanggalTransaksi;
    private String buktiFotoPath;

    public ItemAnggaran() {
        this.satuan = "Rp";
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getKegiatanId() {
        return kegiatanId;
    }

    public void setKegiatanId(int kegiatanId) {
        this.kegiatanId = kegiatanId;
    }

    public String getNamaKegiatan() {
        return namaKegiatan;
    }

    public void setNamaKegiatan(String namaKegiatan) {
        this.namaKegiatan = namaKegiatan;
    }

    public String getKategoriBiaya() {
        return kategoriBiaya;
    }

    public void setKategoriBiaya(String kategoriBiaya) {
        this.kategoriBiaya = kategoriBiaya;
    }

    public BigDecimal getVolume() {
        return volume;
    }

    public void setVolume(BigDecimal volume) {
        this.volume = volume;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public BigDecimal getHargaSatuan() {
        return hargaSatuan;
    }

    public void setHargaSatuan(BigDecimal hargaSatuan) {
        this.hargaSatuan = hargaSatuan;
    }

    public String getSatuan() {
        return satuan;
    }

    public void setSatuan(String satuan) {
        this.satuan = satuan;
    }

    public BigDecimal getJumlah() {
        return jumlah;
    }

    public void setJumlah(BigDecimal jumlah) {
        this.jumlah = jumlah;
    }

    public String getKeterangan() {
        return keterangan;
    }

    public void setKeterangan(String keterangan) {
        this.keterangan = keterangan;
    }

    public LocalDate getTanggalTransaksi() {
        return tanggalTransaksi;
    }

    public void setTanggalTransaksi(LocalDate tanggalTransaksi) {
        this.tanggalTransaksi = tanggalTransaksi;
    }

    public String getBuktiFotoPath() {
        return buktiFotoPath;
    }

    public void setBuktiFotoPath(String buktiFotoPath) {
        this.buktiFotoPath = buktiFotoPath;
    }
}

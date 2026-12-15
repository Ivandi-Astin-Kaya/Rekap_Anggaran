package rekapanggaran.model;

import java.time.LocalDate;

public class Periode {
    private int id;
    private String kodePeriode;
    private String namaPeriode;
    private LocalDate tanggalMulai;
    private LocalDate tanggalSelesai;
    private boolean statusAktif = true;
    private String keterangan;

    public Periode() {
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getKodePeriode() {
        return kodePeriode;
    }

    public void setKodePeriode(String kodePeriode) {
        this.kodePeriode = kodePeriode;
    }

    public String getNamaPeriode() {
        return namaPeriode;
    }

    public void setNamaPeriode(String namaPeriode) {
        this.namaPeriode = namaPeriode;
    }

    public LocalDate getTanggalMulai() {
        return tanggalMulai;
    }

    public void setTanggalMulai(LocalDate tanggalMulai) {
        this.tanggalMulai = tanggalMulai;
    }

    public LocalDate getTanggalSelesai() {
        return tanggalSelesai;
    }

    public void setTanggalSelesai(LocalDate tanggalSelesai) {
        this.tanggalSelesai = tanggalSelesai;
    }

    public boolean isStatusAktif() {
        return statusAktif;
    }

    public void setStatusAktif(boolean statusAktif) {
        this.statusAktif = statusAktif;
    }

    public String getKeterangan() {
        return keterangan;
    }

    public void setKeterangan(String keterangan) {
        this.keterangan = keterangan;
    }

    @Override
    public String toString() {
        return namaPeriode + " (" + kodePeriode + ")";
    }
}
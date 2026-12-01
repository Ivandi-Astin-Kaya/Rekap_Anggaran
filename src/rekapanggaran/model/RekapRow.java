package rekapanggaran.model;

import java.math.BigDecimal;

public class RekapRow {
    private String label;
    private String infoTambahan;
    private BigDecimal totalRencana;
    private BigDecimal totalRealisasi;
    private BigDecimal selisih;

    public RekapRow(String label, String infoTambahan, BigDecimal totalRencana, BigDecimal totalRealisasi, BigDecimal selisih) {
        this.label = label;
        this.infoTambahan = infoTambahan;
        this.totalRencana = totalRencana != null ? totalRencana : BigDecimal.ZERO;
        this.totalRealisasi = totalRealisasi != null ? totalRealisasi : BigDecimal.ZERO;
        this.selisih = selisih != null ? selisih : BigDecimal.ZERO;
    }

    public String getLabel() {
        return label;
    }

    public String getInfoTambahan() {
        return infoTambahan;
    }

    public BigDecimal getTotalRencana() {
        return totalRencana;
    }

    public BigDecimal getTotalRealisasi() {
        return totalRealisasi;
    }

    public BigDecimal getSelisih() {
        return selisih;
    }
}

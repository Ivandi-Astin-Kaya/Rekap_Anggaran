package rekapanggaran.model;

import java.math.BigDecimal;

public class SelisihItem {
    private String kategoriBiaya;
    private BigDecimal totalRencana;
    private BigDecimal totalRealisasi;
    private BigDecimal selisih;

    public SelisihItem(String kategoriBiaya, BigDecimal totalRencana, BigDecimal totalRealisasi, BigDecimal selisih) {
        this.kategoriBiaya = kategoriBiaya;
        this.totalRencana = totalRencana != null ? totalRencana : BigDecimal.ZERO;
        this.totalRealisasi = totalRealisasi != null ? totalRealisasi : BigDecimal.ZERO;
        this.selisih = selisih != null ? selisih : BigDecimal.ZERO;
    }

    public String getKategoriBiaya() {
        return kategoriBiaya;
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

    public String getStatus() {
        int cmp = selisih.compareTo(BigDecimal.ZERO);
        if (cmp > 0) return "Hemat / Surplus";
        if (cmp < 0) return "Overbudget / Defisit";
        return "Sesuai Anggaran";
    }
}

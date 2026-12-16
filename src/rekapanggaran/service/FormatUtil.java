package rekapanggaran.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public class FormatUtil {
    private static final DecimalFormat RUPIAH_FORMAT;
    private static final DecimalFormat NUMBER_FORMAT;

    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(new Locale("id", "ID"));
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');

        RUPIAH_FORMAT = new DecimalFormat("#,##0", symbols);
        NUMBER_FORMAT = new DecimalFormat("#,##0.##", symbols);
    }

    public static String formatRupiah(BigDecimal amount) {
        if (amount == null) return "Rp 0";
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            return "-Rp " + RUPIAH_FORMAT.format(amount.abs());
        }
        return "Rp " + RUPIAH_FORMAT.format(amount);
    }

    public static String formatAngka(BigDecimal value) {
        if (value == null) return "0";
        return NUMBER_FORMAT.format(value);
    }

    public static BigDecimal persentaseRealisasi(BigDecimal realisasi, BigDecimal rencana, int scale) {
        if (rencana == null || rencana.signum() <= 0) return BigDecimal.ZERO;

        BigDecimal totalRealisasi = realisasi == null ? BigDecimal.ZERO : realisasi;
        return totalRealisasi.multiply(BigDecimal.valueOf(100))
                .divide(rencana, scale, RoundingMode.HALF_UP);
    }
}

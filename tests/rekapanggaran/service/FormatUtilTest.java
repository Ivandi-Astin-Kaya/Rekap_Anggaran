package rekapanggaran.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FormatUtilTest {
    @Test
    void persentaseRealisasiMengembalikanNolUntukRencanaTidakValid() {
        assertEquals(BigDecimal.ZERO, FormatUtil.persentaseRealisasi(BigDecimal.ONE, BigDecimal.ZERO, 1));
        assertEquals(BigDecimal.ZERO, FormatUtil.persentaseRealisasi(BigDecimal.ONE, null, 1));
        assertEquals(BigDecimal.ZERO, FormatUtil.persentaseRealisasi(BigDecimal.ONE, BigDecimal.valueOf(-1), 1));
    }

    @Test
    void persentaseRealisasiMenganggapRealisasiNullSebagaiNol() {
        assertEquals(0, FormatUtil.persentaseRealisasi(null, BigDecimal.TEN, 2).compareTo(BigDecimal.ZERO));
    }

    @Test
    void persentaseRealisasiMembulatkanPembagianBerulangDenganHalfUp() {
        assertEquals(new BigDecimal("33.3"),
                FormatUtil.persentaseRealisasi(BigDecimal.ONE, BigDecimal.valueOf(3), 1));
        assertEquals(new BigDecimal("33.33"),
                FormatUtil.persentaseRealisasi(BigDecimal.ONE, BigDecimal.valueOf(3), 2));
    }

    @Test
    void persentaseRealisasiMenghasilkanNilaiTepat() {
        assertEquals(new BigDecimal("50.0"),
                FormatUtil.persentaseRealisasi(BigDecimal.valueOf(2), BigDecimal.valueOf(4), 1));
    }
}
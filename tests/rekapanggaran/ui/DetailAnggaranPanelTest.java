package rekapanggaran.ui;

import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DetailAnggaranPanelTest {
    @Test
    void memetakanConstraintVolumeHargaDanKategoriKePesanInput() {
        assertEquals("Volume harus lebih besar dari 0.",
                DetailAnggaranPanel.pesanConstraintDatabase(
                        new SQLException("Check constraint 'chk_rencana_volume_positif' is violated.")));
        assertEquals("Harga satuan tidak boleh bernilai negatif.",
                DetailAnggaranPanel.pesanConstraintDatabase(
                        new SQLException("Check constraint 'chk_realisasi_harga_nonnegatif' is violated.")));
        assertEquals("Pilih kategori biaya yang tersedia: Gaji Upah, Perjalanan, Barang/Jasa, atau Bahan.",
                DetailAnggaranPanel.pesanConstraintDatabase(
                        new SQLException("Check constraint 'chk_rencana_kategori_biaya' is violated.")));
    }

    @Test
    void memetakanGeneratedColumnDanTetapMengembalikanNullUntukErrorLain() {
        assertEquals("Jumlah dihitung otomatis dari volume dan harga satuan. Periksa kembali nilai tersebut.",
                DetailAnggaranPanel.pesanConstraintDatabase(
                        new SQLException("The value specified for generated column 'jumlah' is not allowed.", "HY000", 3105)));
        assertNull(DetailAnggaranPanel.pesanConstraintDatabase(new SQLException("Connection timed out.", "08S01")));
    }
}
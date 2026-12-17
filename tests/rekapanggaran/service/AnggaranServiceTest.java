package rekapanggaran.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rekapanggaran.model.ItemAnggaran;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnggaranServiceTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void validasiTanggalTransaksiMenerimaTanggalIsoYangValid() {
        assertEquals(LocalDate.of(2026, 12, 15), AnggaranService.validasiTanggalTransaksi("2026-12-15"));
    }

    @Test
    void validasiTanggalTransaksiMenolakNilaiKosongDanFormatSalah() {
        assertThrows(IllegalArgumentException.class, () -> AnggaranService.validasiTanggalTransaksi(" "));
        assertThrows(IllegalArgumentException.class, () -> AnggaranService.validasiTanggalTransaksi("15/12/2026"));
    }

    @Test
    void validasiItemMenerimaSemuaKategoriResmiDanHargaNol() {
        for (String kategori : AnggaranService.KATEGORI_BIAYA_VALID) {
            ItemAnggaran item = validasiItem(kategori, "1", "0");
            assertEquals(kategori, item.getKategoriBiaya());
            assertEquals(new BigDecimal("0.00"), item.getJumlah());
        }
    }

    @Test
    void validasiItemMenolakKategoriDiLuarDaftarResmi() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> validasiItem("Transportasi", "1", "1000"));

        assertTrue(exception.getMessage().contains("Kategori biaya harus salah satu"));
    }

    @Test
    void validasiItemMenerimaVolumePositifDanMenolakNolAtauNegatif() {
        assertEquals(new BigDecimal("2000.00"), validasiItem("Bahan", "2", "1000").getJumlah());

        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> validasiItem("Bahan", "0", "1000")).getMessage().contains("lebih besar dari 0"));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> validasiItem("Bahan", "-1", "1000")).getMessage().contains("lebih besar dari 0"));
    }

    @Test
    void validasiItemMenolakHargaSatuanNegatif() {
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> validasiItem("Perjalanan", "1", "-1")).getMessage().contains("tidak boleh bernilai negatif"));
    }

    @Test
    void simpanBuktiFotoMenyalinGambarDanSalinanDapatDihapus() throws IOException {
        Path sumber = temporaryDirectory.resolve("bukti.png");
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", sumber.toFile());
        Path folderBukti = Path.of("data", "bukti-realisasi");
        boolean folderSudahAda = Files.exists(folderBukti);
        String pathTersimpan = null;

        try {
            pathTersimpan = AnggaranService.simpanBuktiFoto(sumber);
            Path salinan = AnggaranService.resolveBuktiFotoPath(pathTersimpan);
            assertNotNull(salinan);
            assertTrue(pathTersimpan.startsWith("data/bukti-realisasi/"));
            assertTrue(Files.isRegularFile(salinan));
            assertTrue(ImageIO.read(salinan.toFile()) != null);
        } finally {
            AnggaranService.hapusSalinanBuktiBaru(pathTersimpan);
            if (!folderSudahAda) Files.deleteIfExists(folderBukti);
        }
    }

    @Test
    void simpanBuktiFotoMenolakEkstensiTidakDidukungDanGambarRusak() throws IOException {
        Path bukanGambar = temporaryDirectory.resolve("bukti.txt");
        Files.writeString(bukanGambar, "bukan gambar");
        Path gambarRusak = temporaryDirectory.resolve("rusak.png");
        Files.writeString(gambarRusak, "bukan png");
        Path folderBukti = Path.of("data", "bukti-realisasi");
        long jumlahFileSebelum = jumlahFile(folderBukti);

        assertThrows(IOException.class, () -> AnggaranService.simpanBuktiFoto(bukanGambar));
        assertThrows(IOException.class, () -> AnggaranService.simpanBuktiFoto(gambarRusak));
        assertEquals(jumlahFileSebelum, jumlahFile(folderBukti));
    }

    private long jumlahFile(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) return 0;
        try (var files = Files.list(folder)) {
            return files.count();
        }
    }

    private ItemAnggaran validasiItem(String kategori, String volume, String harga) {
        return AnggaranService.validasiItemAnggaran(1, kategori, volume, "pcs", harga, "Rp", "Tes item");
    }
}
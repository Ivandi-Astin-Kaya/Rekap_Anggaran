package rekapanggaran.service;

import rekapanggaran.model.ItemAnggaran;
import rekapanggaran.model.Kegiatan;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public class AnggaranService {
    public static final List<String> KATEGORI_BIAYA_VALID = List.of(
            "Gaji Upah", "Perjalanan", "Barang/Jasa", "Bahan"
    );
    private static final Set<String> EKSTENSI_FOTO_DIDUKUNG = Set.of("jpg", "jpeg", "png", "gif", "bmp");
    private static final Set<String> KATEGORI_BIAYA_SET = Set.copyOf(KATEGORI_BIAYA_VALID);
    private static final Path FOLDER_BUKTI = Path.of("data", "bukti-realisasi");

    public static Kegiatan validasiKegiatan(String nama, String tanggalStr, String keterangan) {
        if (nama == null || nama.trim().isEmpty()) {
            throw new IllegalArgumentException("Nama kegiatan wajib diisi.");
        }
        if (tanggalStr == null || tanggalStr.trim().isEmpty()) {
            throw new IllegalArgumentException("Tanggal kegiatan wajib diisi (format YYYY-MM-DD).");
        }
        LocalDate tanggal;
        try {
            tanggal = LocalDate.parse(tanggalStr.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Format tanggal tidak valid. Gunakan format YYYY-MM-DD (contoh: 2026-12-15).");
        }

        Kegiatan k = new Kegiatan();
        k.setNamaKegiatan(nama.trim());
        k.setTanggalKegiatan(tanggal);
        k.setKeterangan(keterangan != null ? keterangan.trim() : "");
        return k;
    }

    public static BigDecimal hitungJumlah(BigDecimal volume, BigDecimal hargaSatuan) {
        if (volume == null || hargaSatuan == null) {
            return BigDecimal.ZERO;
        }
        return volume.multiply(hargaSatuan).setScale(2, RoundingMode.HALF_UP);
    }

    public static LocalDate validasiTanggalTransaksi(String tanggalStr) {
        if (tanggalStr == null || tanggalStr.trim().isEmpty()) {
            throw new IllegalArgumentException("Tanggal transaksi wajib diisi (format YYYY-MM-DD).");
        }
        try {
            return LocalDate.parse(tanggalStr.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "Format tanggal transaksi tidak valid. Gunakan format YYYY-MM-DD (contoh: 2026-12-15).");
        }
    }

    public static String simpanBuktiFoto(Path sumber) throws IOException {
        if (sumber == null || !Files.isRegularFile(sumber) || !Files.isReadable(sumber)) {
            throw new IOException("File foto bukti tidak ditemukan atau tidak dapat dibaca.");
        }

        String namaFile = sumber.getFileName().toString();
        int titik = namaFile.lastIndexOf('.');
        String ekstensi = titik < 0 ? "" : namaFile.substring(titik + 1).toLowerCase(Locale.ROOT);
        if (!EKSTENSI_FOTO_DIDUKUNG.contains(ekstensi)) {
            throw new IOException("Format foto tidak didukung. Pilih file JPG, JPEG, PNG, GIF, atau BMP.");
        }

        BufferedImage gambar = ImageIO.read(sumber.toFile());
        if (gambar == null) {
            throw new IOException("File yang dipilih bukan gambar yang dapat dibaca.");
        }
        gambar.flush();

        Path folder = folderBuktiAbsolut();
        Files.createDirectories(folder);
        String namaSalinan = UUID.randomUUID() + "." + ekstensi;
        Path tujuan = folder.resolve(namaSalinan);
        try {
            Files.copy(sumber, tujuan);
        } catch (IOException e) {
            Files.deleteIfExists(tujuan);
            throw e;
        }
        return FOLDER_BUKTI.resolve(namaSalinan).toString().replace('\\', '/');
    }

    public static Path resolveBuktiFotoPath(String buktiFotoPath) {
        if (buktiFotoPath == null || buktiFotoPath.isBlank()) return null;
        Path path = Path.of(buktiFotoPath);
        return path.isAbsolute() ? path.normalize() : Path.of("").toAbsolutePath().resolve(path).normalize();
    }

    public static void hapusSalinanBuktiBaru(String buktiFotoPath) throws IOException {
        if (buktiFotoPath == null || buktiFotoPath.isBlank()) return;
        Path folder = folderBuktiAbsolut();
        Path path = Path.of(buktiFotoPath);
        if (path.isAbsolute()) {
            throw new IOException("Path bukti bukan salinan yang dikelola aplikasi.");
        }
        Path tujuan = Path.of("").toAbsolutePath().resolve(path).normalize();
        if (!tujuan.startsWith(folder) || tujuan.equals(folder)) {
            throw new IOException("Path bukti berada di luar folder bukti aplikasi.");
        }
        Files.deleteIfExists(tujuan);
    }

    private static Path folderBuktiAbsolut() {
        return Path.of("").toAbsolutePath().resolve(FOLDER_BUKTI).normalize();
    }

    public static ItemAnggaran validasiItemAnggaran(
            int kegiatanId,
            String kategoriBiaya,
            String volumeStr,
            String unit,
            String hargaSatuanStr,
            String satuan,
            String keterangan
    ) {
        String kategoriClean = kategoriBiaya == null ? "" : kategoriBiaya.trim();
        if (!KATEGORI_BIAYA_SET.contains(kategoriClean)) {
            throw new IllegalArgumentException(
                    "Kategori biaya harus salah satu dari: " + String.join(", ", KATEGORI_BIAYA_VALID) + ".");
        }
        if (volumeStr == null || volumeStr.trim().isEmpty()) {
            throw new IllegalArgumentException("Volume wajib diisi.");
        }
        BigDecimal volume;
        try {
            volume = new BigDecimal(volumeStr.trim().replace(",", "."));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Volume harus berupa angka yang valid.");
        }
        if (volume.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Volume harus lebih besar dari 0.");
        }

        if (unit == null || unit.trim().isEmpty()) {
            throw new IllegalArgumentException("Unit satuan barang/jasa wajib diisi (contoh: pcs, box, paket).");
        }

        if (hargaSatuanStr == null || hargaSatuanStr.trim().isEmpty()) {
            throw new IllegalArgumentException("Harga satuan wajib diisi.");
        }
        BigDecimal hargaSatuan;
        try {
            hargaSatuan = new BigDecimal(hargaSatuanStr.trim().replace(",", "."));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Harga satuan harus berupa angka yang valid.");
        }
        if (hargaSatuan.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Harga satuan tidak boleh bernilai negatif.");
        }

        String satuanClean = (satuan == null || satuan.trim().isEmpty()) ? "Rp" : satuan.trim();
        BigDecimal jumlah = hitungJumlah(volume, hargaSatuan);

        ItemAnggaran item = new ItemAnggaran();
        item.setKegiatanId(kegiatanId);
        item.setKategoriBiaya(kategoriClean);
        item.setVolume(volume);
        item.setUnit(unit.trim());
        item.setHargaSatuan(hargaSatuan);
        item.setSatuan(satuanClean);
        item.setJumlah(jumlah);
        item.setKeterangan(keterangan != null ? keterangan.trim() : "");
        return item;
    }
}

package rekapanggaran.service;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import rekapanggaran.model.ItemAnggaran;
import rekapanggaran.model.Kegiatan;
import rekapanggaran.model.RekapRow;

import java.awt.Color;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

public class LaporanEksporService {
    private static final String FONT_NAME = "Times New Roman";
    private static final int FONT_SIZE = 12;
    private static final int LEBAR_TABEL_TWIPS = 10466;
    private static final int[] LEBAR_KOLOM_EXCEL = {6, 32, 24, 11, 12, 19, 19};
    private static final int[] LEBAR_KOLOM_DASHBOARD_KEGIATAN_TWIPS = {3400, 1400, 1900, 1900, 1866};
    private static final int[] LEBAR_KOLOM_DASHBOARD_KATEGORI_TWIPS = {5200, 2633, 2633};
    private static final int[] LEBAR_KOLOM_DASHBOARD_KEGIATAN_EXCEL = {36, 18, 20, 20, 20};
    private static final int[] LEBAR_KOLOM_DASHBOARD_KATEGORI_EXCEL = {36, 22, 22};

    public static String judulLaporanPeriode(String namaPeriode) {
        return "Rekapitulasi Anggaran" + (namaPeriode == null || namaPeriode.isBlank()
                ? "" : " " + namaPeriode.trim());
    }

    public static String namaFileLaporanPeriode(String namaPeriode) {
        String aman = judulLaporanPeriode(namaPeriode)
                .replaceAll("[\\\\/:*?\"<>|]", "_")
                .replaceAll("[\\p{Cntrl}]", "_")
                .trim();
        while (aman.endsWith(".") || aman.endsWith(" ")) {
            aman = aman.substring(0, aman.length() - 1);
        }
        return aman.isEmpty() ? "Rekapitulasi Anggaran" : aman;
    }

    public void eksporDashboardUtamaWord(Path tujuan, List<RekapRow> kegiatan,
                                         List<RekapRow> jenisBiaya) throws IOException {
        eksporDashboardUtamaWord(tujuan, kegiatan, jenisBiaya, null);
    }

    public void eksporDashboardUtamaWord(Path tujuan, List<RekapRow> kegiatan,
                                         List<RekapRow> jenisBiaya, String namaPeriode) throws IOException {
        String[][] dataKegiatan = dataRingkasanKegiatan(kegiatan);
        String[][] dataKategori = dataAnggaranKategori(jenisBiaya);

        try (XWPFDocument dokumen = new XWPFDocument()) {
            aturHalamanA4(dokumen);
            tambahParagraf(dokumen, judulLaporanPeriode(namaPeriode), true);
            tambahParagraf(dokumen, "Ringkasan Kegiatan", true);
            buatTabelDashboardWord(dokumen, dataKegiatan, LEBAR_KOLOM_DASHBOARD_KEGIATAN_TWIPS);
            tambahParagraf(dokumen, "Anggaran per Kategori", true);
            buatTabelDashboardWord(dokumen, dataKategori, LEBAR_KOLOM_DASHBOARD_KATEGORI_TWIPS);

            try (var output = Files.newOutputStream(tujuan)) {
                dokumen.write(output);
            }
        }
    }

    public void eksporDashboardUtamaExcel(Path tujuan, List<RekapRow> kegiatan,
                                          List<RekapRow> jenisBiaya) throws IOException {
        eksporDashboardUtamaExcel(tujuan, kegiatan, jenisBiaya, null);
    }

    public void eksporDashboardUtamaExcel(Path tujuan, List<RekapRow> kegiatan,
                                          List<RekapRow> jenisBiaya, String namaPeriode) throws IOException {
        String[][] dataKegiatan = dataRingkasanKegiatan(kegiatan);
        String[][] dataKategori = dataAnggaranKategori(jenisBiaya);

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            CellStyle judul = buatGaya(workbook, true, false);
            CellStyle header = buatGaya(workbook, true, true);
            header.setWrapText(true);
            CellStyle isi = buatGaya(workbook, false, false);
            isi.setWrapText(true);
            CellStyle headerTabel = gayaRataTengah(workbook, gayaDenganGaris(workbook, header));
            CellStyle isiTabel = gayaDenganGaris(workbook, isi);

            Sheet laporan = workbook.createSheet("Laporan");
            Row judulPeriode = laporan.createRow(0);
            isiCell(judulPeriode, 0, judulLaporanPeriode(namaPeriode), judul);
            laporan.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(0, 0, 0, 4));
            int barisBerikutnya = buatTabelDashboardExcel(laporan, 2,
                    "Ringkasan Kegiatan", dataKegiatan, 1, judul, headerTabel, isiTabel);
            buatTabelDashboardExcel(laporan, barisBerikutnya,
                    "Anggaran per Kategori", dataKategori, 1, judul, headerTabel, isiTabel);

            int jumlahKolom = Math.max(LEBAR_KOLOM_DASHBOARD_KEGIATAN_EXCEL.length,
                    LEBAR_KOLOM_DASHBOARD_KATEGORI_EXCEL.length);
            for (int kolom = 0; kolom < jumlahKolom; kolom++) {
                int lebarKegiatan = kolom < LEBAR_KOLOM_DASHBOARD_KEGIATAN_EXCEL.length
                        ? LEBAR_KOLOM_DASHBOARD_KEGIATAN_EXCEL[kolom] : 0;
                int lebarKategori = kolom < LEBAR_KOLOM_DASHBOARD_KATEGORI_EXCEL.length
                        ? LEBAR_KOLOM_DASHBOARD_KATEGORI_EXCEL[kolom] : 0;
                laporan.setColumnWidth(kolom, Math.max(lebarKegiatan, lebarKategori) * 256);
            }

            try (var output = Files.newOutputStream(tujuan)) {
                workbook.write(output);
            }
        }
    }

    public void eksporWord(Path tujuan, Kegiatan kegiatan, List<ItemAnggaran> rencana,
                           List<ItemAnggaran> realisasi) throws IOException {
        eksporWord(tujuan, kegiatan, rencana, realisasi, null);
    }

    public void eksporWord(Path tujuan, Kegiatan kegiatan, List<ItemAnggaran> rencana,
                           List<ItemAnggaran> realisasi, String namaPeriode) throws IOException {
        BigDecimal totalRencana = jumlahkan(rencana);
        BigDecimal totalRealisasi = jumlahkan(realisasi);

        try (XWPFDocument dokumen = new XWPFDocument()) {
            aturHalamanA4(dokumen);
            tambahParagraf(dokumen, judulLaporanPeriode(namaPeriode), true);
            tambahParagraf(dokumen, "Laporan Kegiatan: " + kegiatan.getNamaKegiatan(), true);
            tambahParagraf(dokumen, "Tanggal: " + kegiatan.getTanggalKegiatan(), false);

            tambahParagraf(dokumen, "Ringkasan Realisasi Anggaran", true);
            buatTabelRingkasan(dokumen, totalRencana, totalRealisasi);

            tambahParagraf(dokumen, "Rancangan Anggaran", true);
            buatTabelRincian(dokumen, rencana, totalRencana);

            tambahParagraf(dokumen, "Realisasi Anggaran (Rincian)", true);
            buatTabelRincian(dokumen, realisasi, totalRealisasi);

            try (var output = Files.newOutputStream(tujuan)) {
                dokumen.write(output);
            }
        }
    }

    public void eksporExcel(Path tujuan, Kegiatan kegiatan, List<ItemAnggaran> rencana,
                            List<ItemAnggaran> realisasi) throws IOException {
        eksporExcel(tujuan, kegiatan, rencana, realisasi, null);
    }

    public void eksporExcel(Path tujuan, Kegiatan kegiatan, List<ItemAnggaran> rencana,
                            List<ItemAnggaran> realisasi, String namaPeriode) throws IOException {
        BigDecimal totalRencana = jumlahkan(rencana);
        BigDecimal totalRealisasi = jumlahkan(realisasi);

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet laporan = workbook.createSheet("Laporan");
            CellStyle normal = buatGaya(workbook, false, false);
            CellStyle tebal = buatGaya(workbook, true, false);
            CellStyle header = buatGaya(workbook, true, true);
            header.setWrapText(true);
            CellStyle bungkus = buatGaya(workbook, false, false);
            bungkus.setWrapText(true);
            CellStyle headerTabel = gayaDenganGaris(workbook, header);
            CellStyle normalTabel = gayaDenganGaris(workbook, normal);
            CellStyle bungkusTabel = gayaDenganGaris(workbook, bungkus);
            CellStyle tebalTabel = gayaDenganGaris(workbook, tebal);
            CellStyle headerRataTengah = gayaRataTengah(workbook, headerTabel);
            CellStyle normalRataTengah = gayaRataTengah(workbook, normalTabel);
            CellStyle tebalRataTengah = gayaRataTengah(workbook, tebalTabel);

            Row judulPeriode = laporan.createRow(0);
            isiCell(judulPeriode, 0, judulLaporanPeriode(namaPeriode), tebal);
            laporan.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(0, 0, 0, 6));
            Row judulKegiatan = laporan.createRow(1);
            isiCell(judulKegiatan, 0, "Laporan Kegiatan: " + kegiatan.getNamaKegiatan(), tebal);
            laporan.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(1, 1, 0, 6));
            Row tanggal = laporan.createRow(2);
            isiCell(tanggal, 0, "Tanggal: " + kegiatan.getTanggalKegiatan(), normal);

            Row judulRingkasan = laporan.createRow(4);
            isiCell(judulRingkasan, 0, "Ringkasan Realisasi Anggaran", tebal);
            laporan.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(4, 4, 0, 2));
            int baris = buatRingkasanExcel(laporan, 5, headerTabel, normalTabel, tebalTabel,
                    headerRataTengah, normalRataTengah, tebalRataTengah,
                    totalRencana, totalRealisasi);

            baris += 2;
            isiCell(laporan.createRow(baris), 0, "Rancangan Anggaran", tebal);
            baris++;
            baris = buatRincianExcel(laporan, baris, rencana, totalRencana,
                    headerTabel, normalTabel, bungkusTabel, tebalTabel,
                    headerRataTengah, normalRataTengah, tebalRataTengah);

            baris += 2;
            isiCell(laporan.createRow(baris), 0, "Realisasi Anggaran (Rincian)", tebal);
            baris++;
            buatRincianExcel(laporan, baris, realisasi, totalRealisasi,
                    headerTabel, normalTabel, bungkusTabel, tebalTabel,
                    headerRataTengah, normalRataTengah, tebalRataTengah);

            for (int kolom = 0; kolom < LEBAR_KOLOM_EXCEL.length; kolom++) {
                laporan.setColumnWidth(kolom, LEBAR_KOLOM_EXCEL[kolom] * 256);
            }

            try (var output = Files.newOutputStream(tujuan)) {
                workbook.write(output);
            }
        }
    }

    private String[][] dataRingkasanKegiatan(List<RekapRow> daftar) {
        String[][] data = new String[daftar.size() + 1][5];
        data[0] = new String[]{"Kegiatan", "Tanggal", "Total Rencana", "Total Realisasi", "Selisih"};
        for (int indeks = 0; indeks < daftar.size(); indeks++) {
            RekapRow row = daftar.get(indeks);
            data[indeks + 1] = new String[]{
                    teks(row.getLabel()), teks(row.getInfoTambahan()), formatRupiah(row.getTotalRencana()),
                    formatRupiah(row.getTotalRealisasi()), formatRupiah(row.getSelisih())
            };
        }
        return data;
    }

    private String[][] dataAnggaranKategori(List<RekapRow> daftar) {
        String[][] data = new String[daftar.size() + 1][3];
        data[0] = new String[]{"Kategori", "Rencana", "Realisasi"};
        for (int indeks = 0; indeks < daftar.size(); indeks++) {
            RekapRow row = daftar.get(indeks);
            data[indeks + 1] = new String[]{
                    teks(row.getLabel()), formatRupiah(row.getTotalRencana()), formatRupiah(row.getTotalRealisasi())
            };
        }
        return data;
    }

    private void buatTabelDashboardWord(XWPFDocument dokumen, String[][] data, int[] lebarKolomTwips) {
        XWPFTable tabel = dokumen.createTable(data.length, data[0].length);
        aturTabel(tabel, lebarKolomTwips);
        for (int baris = 0; baris < data.length; baris++) {
            for (int kolom = 0; kolom < data[baris].length; kolom++) {
                isiCell(tabel.getRow(baris).getCell(kolom), data[baris][kolom], baris == 0, false, baris == 0);
            }
        }
    }

    private int buatTabelDashboardExcel(Sheet sheet, int barisAwal, String judul, String[][] data,
                                        int jarakJudulKeHeader,
                                        CellStyle gayaJudul, CellStyle gayaHeader, CellStyle gayaIsi) {
        Row barisJudul = sheet.createRow(barisAwal);
        isiCell(barisJudul, 0, judul, gayaJudul);
        sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(
                barisAwal, barisAwal, 0, data[0].length - 1));

        Row barisHeader = sheet.createRow(barisAwal + jarakJudulKeHeader);
        for (int kolom = 0; kolom < data[0].length; kolom++) {
            isiCell(barisHeader, kolom, data[0][kolom], gayaHeader);
        }
        for (int indeks = 1; indeks < data.length; indeks++) {
            Row baris = sheet.createRow(barisAwal + indeks + jarakJudulKeHeader);
            for (int kolom = 0; kolom < data[indeks].length; kolom++) {
                isiCell(baris, kolom, data[indeks][kolom], gayaIsi);
            }
        }
        return barisAwal + data.length + 3;
    }

    private void aturHalamanA4(XWPFDocument dokumen) {
        var body = dokumen.getDocument().getBody();
        var section = body.isSetSectPr() ? body.getSectPr() : body.addNewSectPr();
        var ukuran = section.isSetPgSz() ? section.getPgSz() : section.addNewPgSz();
        ukuran.setW(java.math.BigInteger.valueOf(11906));
        ukuran.setH(java.math.BigInteger.valueOf(16838));
        ukuran.setOrient(org.openxmlformats.schemas.wordprocessingml.x2006.main.STPageOrientation.PORTRAIT);
        var margin = section.isSetPgMar() ? section.getPgMar() : section.addNewPgMar();
        margin.setTop(java.math.BigInteger.valueOf(720));
        margin.setBottom(java.math.BigInteger.valueOf(720));
        margin.setLeft(java.math.BigInteger.valueOf(720));
        margin.setRight(java.math.BigInteger.valueOf(720));
    }

    private void tambahParagraf(XWPFDocument dokumen, String teks, boolean bold) {
        XWPFParagraph paragraf = dokumen.createParagraph();
        aturSpasi(paragraf);
        XWPFRun run = paragraf.createRun();
        aturFont(run, bold);
        run.setText(teks == null ? "" : teks);
    }

    private void aturSpasi(XWPFParagraph paragraf) {
        paragraf.setSpacingBefore(0);
        paragraf.setSpacingAfter(0);
        paragraf.setSpacingBetween(1.5);
    }

    private void buatTabelRingkasan(XWPFDocument dokumen, BigDecimal totalRencana,
                                    BigDecimal totalRealisasi) {
        XWPFTable tabel = dokumen.createTable(5, 3);
        aturTabel(tabel, new int[]{1100, 5500, 3866});
        String[][] isi = {
                {"No", "Keterangan", "Total"},
                {"1", "Total Pemasukan", formatRupiah(totalRencana)},
                {"2", "Total Pengeluaran", formatRupiah(totalRealisasi)},
                {"3", "Sisa Anggaran", formatRupiah(totalRencana.subtract(totalRealisasi))},
                {"", "Anggaran Terealisasi", formatPersentase(totalRealisasi, totalRencana)}
        };
        for (int baris = 0; baris < isi.length; baris++) {
            for (int kolom = 0; kolom < isi[baris].length; kolom++) {
                isiCell(tabel.getRow(baris).getCell(kolom), isi[baris][kolom],
                        baris == 0, baris == isi.length - 1, baris == 0 || kolom == 0);
            }
        }
    }

    private void buatTabelRincian(XWPFDocument dokumen, List<ItemAnggaran> daftar, BigDecimal total) {
        String[] header = {"No", "Keterangan", "Kategori Biaya", "Volume", "Unit", "Harga Satuan", "Jumlah"};
        XWPFTable tabel = dokumen.createTable(1 + daftar.size() + 1, header.length);
        aturTabel(tabel, new int[]{500, 3000, 2050, 850, 850, 1600, 1616});
        for (int kolom = 0; kolom < header.length; kolom++) {
            isiCell(tabel.getRow(0).getCell(kolom), header[kolom], true, false, true);
        }
        for (int indeks = 0; indeks < daftar.size(); indeks++) {
            ItemAnggaran item = daftar.get(indeks);
            String[] baris = {
                    String.valueOf(indeks + 1), teks(item.getKeterangan()), teks(item.getKategoriBiaya()),
                    FormatUtil.formatAngka(item.getVolume()), teks(item.getUnit()),
                    formatRupiah(item.getHargaSatuan()), formatRupiah(item.getJumlah())
            };
            for (int kolom = 0; kolom < baris.length; kolom++) {
                isiCell(tabel.getRow(indeks + 1).getCell(kolom), baris[kolom], false, false, kolom == 0);
            }
        }
        int barisFooter = tabel.getNumberOfRows() - 1;
        isiCell(tabel.getRow(barisFooter).getCell(0), "", false, true, true);
        isiCell(tabel.getRow(barisFooter).getCell(1), "Total Keseluruhan", false, true);
        for (int kolom = 2; kolom < header.length - 1; kolom++) {
            isiCell(tabel.getRow(barisFooter).getCell(kolom), "", false, true);
        }
        isiCell(tabel.getRow(barisFooter).getCell(header.length - 1), formatRupiah(total), false, true);
    }

    private void aturTabel(XWPFTable tabel, int[] lebarKolomTwips) {
        var properties = tabel.getCTTbl().getTblPr();
        var tableWidth = properties.isSetTblW() ? properties.getTblW() : properties.addNewTblW();
        tableWidth.setW(java.math.BigInteger.valueOf(LEBAR_TABEL_TWIPS));
        tableWidth.setType(org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblWidth.DXA);
        var layout = properties.isSetTblLayout()
                ? properties.getTblLayout() : properties.addNewTblLayout();
        layout.setType(org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblLayoutType.FIXED);

        var grid = tabel.getCTTbl().getTblGrid();
        if (grid == null) {
            grid = tabel.getCTTbl().addNewTblGrid();
        }
        for (int kolom = 0; kolom < lebarKolomTwips.length; kolom++) {
            if (kolom >= grid.sizeOfGridColArray()) {
                grid.addNewGridCol();
            }
            grid.getGridColArray(kolom).setW(java.math.BigInteger.valueOf(lebarKolomTwips[kolom]));
        }

        for (int indeksBaris = 0; indeksBaris < tabel.getNumberOfRows(); indeksBaris++) {
            var row = tabel.getRow(indeksBaris);
            var rowProperties = row.getCtRow().isSetTrPr()
                    ? row.getCtRow().getTrPr() : row.getCtRow().addNewTrPr();
            rowProperties.addNewCantSplit().setVal(Boolean.TRUE);
            if (indeksBaris == 0) {
                rowProperties.addNewTblHeader().setVal(Boolean.TRUE);
            }
            for (int kolom = 0; kolom < lebarKolomTwips.length; kolom++) {
                var cellProperties = row.getCell(kolom).getCTTc().isSetTcPr()
                        ? row.getCell(kolom).getCTTc().getTcPr()
                        : row.getCell(kolom).getCTTc().addNewTcPr();
                var cellWidth = cellProperties.isSetTcW()
                        ? cellProperties.getTcW() : cellProperties.addNewTcW();
                cellWidth.setW(java.math.BigInteger.valueOf(lebarKolomTwips[kolom]));
                cellWidth.setType(org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblWidth.DXA);
                var noWrap = cellProperties.isSetNoWrap()
                        ? cellProperties.getNoWrap() : cellProperties.addNewNoWrap();
                noWrap.setVal(Boolean.FALSE);
            }
        }
    }

    private void isiCell(XWPFTableCell cell, String nilai, boolean header, boolean footer) {
        isiCell(cell, nilai, header, footer, false);
    }

    private void isiCell(XWPFTableCell cell, String nilai, boolean header, boolean footer,
                         boolean rataTengah) {
        cell.setText("");
        if (header) {
            cell.setColor("F2F2F2");
        }
        XWPFParagraph paragraf = cell.getParagraphs().get(0);
        aturSpasi(paragraf);
        if (rataTengah) {
            paragraf.setAlignment(ParagraphAlignment.CENTER);
        }
        XWPFRun run = paragraf.createRun();
        aturFont(run, header || footer);
        run.setText(nilai == null ? "" : nilai);
    }

    private void aturFont(XWPFRun run, boolean bold) {
        run.setFontFamily(FONT_NAME);
        run.setFontSize(FONT_SIZE);
        run.setBold(bold);
    }

    private int buatRingkasanExcel(Sheet sheet, int mulai, CellStyle header, CellStyle normal,
                                   CellStyle tebal, CellStyle headerRataTengah,
                                   CellStyle normalRataTengah, CellStyle tebalRataTengah,
                                   BigDecimal totalRencana, BigDecimal totalRealisasi) {
        String[] judul = {"No", "Keterangan", "Total"};
        Row barisHeader = sheet.createRow(mulai);
        for (int kolom = 0; kolom < judul.length; kolom++) {
            isiCell(barisHeader, kolom, judul[kolom], headerRataTengah);
        }
        String[][] isi = {
                {"1", "Total Pemasukan", formatRupiah(totalRencana)},
                {"2", "Total Pengeluaran", formatRupiah(totalRealisasi)},
                {"3", "Sisa Anggaran", formatRupiah(totalRencana.subtract(totalRealisasi))}
        };
        for (int i = 0; i < isi.length; i++) {
            Row baris = sheet.createRow(mulai + i + 1);
            for (int kolom = 0; kolom < isi[i].length; kolom++) {
                isiCell(baris, kolom, isi[i][kolom], kolom == 0 ? normalRataTengah : normal);
            }
        }
        Row footer = sheet.createRow(mulai + isi.length + 1);
        isiCell(footer, 0, "", tebalRataTengah);
        isiCell(footer, 1, "Anggaran Terealisasi", tebal);
        isiCell(footer, 2, formatPersentase(totalRealisasi, totalRencana), tebal);
        return mulai + isi.length + 2;
    }

    private int buatRincianExcel(Sheet sheet, int mulai, List<ItemAnggaran> daftar, BigDecimal total,
                                 CellStyle header, CellStyle normal, CellStyle bungkus, CellStyle tebal,
                                 CellStyle headerRataTengah, CellStyle normalRataTengah,
                                 CellStyle tebalRataTengah) {
        String[] kolomHeader = {"No", "Keterangan", "Kategori Biaya", "Volume", "Unit", "Harga Satuan", "Jumlah"};
        Row barisHeader = sheet.createRow(mulai);
        for (int kolom = 0; kolom < kolomHeader.length; kolom++) {
            isiCell(barisHeader, kolom, kolomHeader[kolom], headerRataTengah);
        }
        int baris = mulai + 1;
        for (int i = 0; i < daftar.size(); i++) {
            ItemAnggaran item = daftar.get(i);
            Row row = sheet.createRow(baris++);
            isiCell(row, 0, String.valueOf(i + 1), normalRataTengah);
            isiCell(row, 1, teks(item.getKeterangan()), bungkus);
            isiCell(row, 2, teks(item.getKategoriBiaya()), bungkus);
            isiCell(row, 3, FormatUtil.formatAngka(item.getVolume()), normal);
            isiCell(row, 4, teks(item.getUnit()), normal);
            isiCell(row, 5, formatRupiah(item.getHargaSatuan()), normal);
            isiCell(row, 6, formatRupiah(item.getJumlah()), normal);
        }
        Row footer = sheet.createRow(baris++);
        isiCell(footer, 0, "", tebalRataTengah);
        isiCell(footer, 1, "Total Keseluruhan", tebal);
        for (int kolom = 2; kolom < 6; kolom++) {
            isiCell(footer, kolom, "", tebal);
        }
        isiCell(footer, 6, formatRupiah(total), tebal);
        return baris;
    }

    private CellStyle buatGaya(Workbook workbook, boolean bold, boolean header) {
        Font font = workbook.createFont();
        font.setFontName(FONT_NAME);
        font.setFontHeightInPoints((short) FONT_SIZE);
        font.setBold(bold);
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
        if (header) {
            ((XSSFCellStyle) style).setFillForegroundColor(
                    new org.apache.poi.xssf.usermodel.XSSFColor(
                            new Color(242, 242, 242), new org.apache.poi.xssf.usermodel.DefaultIndexedColorMap()));
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }
        return style;
    }

    private CellStyle gayaDenganGaris(Workbook workbook, CellStyle dasar) {
        CellStyle style = workbook.createCellStyle();
        style.cloneStyleFrom(dasar);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        return style;
    }

    private CellStyle gayaRataTengah(Workbook workbook, CellStyle dasar) {
        CellStyle style = workbook.createCellStyle();
        style.cloneStyleFrom(dasar);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private void isiCell(Row row, int kolom, String nilai, CellStyle style) {
        Cell cell = row.createCell(kolom);
        cell.setCellValue(nilai == null ? "" : nilai);
        cell.setCellStyle(style);
    }

    private BigDecimal jumlahkan(List<ItemAnggaran> daftar) {
        return daftar.stream()
                .map(ItemAnggaran::getJumlah)
                .filter(nilai -> nilai != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private String formatRupiah(BigDecimal nilai) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.forLanguageTag("id-ID"));
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        BigDecimal jumlah = nilai == null ? BigDecimal.ZERO : nilai;
        String format = new DecimalFormat("#,##0", symbols).format(jumlah.abs());
        return jumlah.signum() < 0 ? "-Rp" + format : "Rp" + format;
    }

    private String formatPersentase(BigDecimal realisasi, BigDecimal rencana) {
        BigDecimal persen = rencana == null || rencana.signum() == 0
                ? BigDecimal.ZERO
                : realisasi.multiply(BigDecimal.valueOf(100))
                .divide(rencana, 2, RoundingMode.HALF_UP);
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.forLanguageTag("id-ID"));
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat("0.00", symbols).format(persen) + "%";
    }

    private String teks(String value) {
        return value == null ? "" : value;
    }
}
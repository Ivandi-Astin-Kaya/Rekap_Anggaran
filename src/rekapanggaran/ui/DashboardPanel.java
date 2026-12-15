package rekapanggaran.ui;

import rekapanggaran.dao.RekapDAO;
import rekapanggaran.model.RekapRow;
import rekapanggaran.service.FormatUtil;
import rekapanggaran.service.LaporanEksporService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

public class DashboardPanel extends JPanel {
    private final RekapDAO rekapDAO = new RekapDAO();
    private final LaporanEksporService laporanEksporService = new LaporanEksporService();
    private final JButton btnExportWord = new JButton("Export Word");
    private final JButton btnExportExcel = new JButton("Export Excel");

    private final JLabel lblTotalRencana = new JLabel("Rp 0");
    private final JLabel lblTotalRealisasi = new JLabel("Rp 0");
    private final JLabel lblPersentaseRealisasi = new JLabel("0% dari RAB");
    private final JLabel lblTotalSelisih = new JLabel("Rp 0");

    private final GrafikPerbandinganPanel grafikPanel = new GrafikPerbandinganPanel();
    private final PieChartPanel pieChartPanel = new PieChartPanel();

    private final DefaultTableModel modelKegiatan;
    private final DefaultTableModel modelJenisBiaya;

    private List<RekapRow> listKegiatan = Collections.emptyList();
    private List<RekapRow> listJenisBiaya = Collections.emptyList();
    private Integer periodeId;
    private String namaPeriode;

    public DashboardPanel() {
        setLayout(new BorderLayout());
        setBackground(UiStyle.CANVAS);
        setBorder(BorderFactory.createEmptyBorder(12, 14, 14, 14));
        grafikPanel.setHorizontalBars(true);
        grafikPanel.setBorder(null);

        // Ringkasan total gabungan
        JPanel cardsPanel = new JPanel(new GridLayout(1, 3, 12, 0));
        cardsPanel.setOpaque(false);
        cardsPanel.add(createSummaryCard("Total RAB", lblTotalRencana, UiStyle.ACCENT));
        JPanel realisasiCard = createSummaryCard("Total realisasi", lblTotalRealisasi, UiStyle.GREEN);
        JPanel realisasiHeading = new JPanel(new BorderLayout());
        realisasiHeading.setOpaque(false);
        realisasiHeading.add(realisasiCard.getComponent(0), BorderLayout.WEST);
        lblPersentaseRealisasi.setForeground(UiStyle.MUTED);
        lblPersentaseRealisasi.setFont(lblPersentaseRealisasi.getFont().deriveFont(12f));
        realisasiHeading.add(lblPersentaseRealisasi, BorderLayout.EAST);
        realisasiCard.add(realisasiHeading, BorderLayout.NORTH);
        cardsPanel.add(realisasiCard);
        cardsPanel.add(createSummaryCard("Selisih (RAB − realisasi)", lblTotalSelisih, new Color(161, 99, 42)));

        // Tabel rekap per kegiatan
        modelKegiatan = new DefaultTableModel(
                new String[]{"Kegiatan", "Tanggal", "Total rencana", "Total realisasi", "Selisih"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable tblKegiatan = new JTable(modelKegiatan);
        styleDashboardTable(tblKegiatan);

        modelJenisBiaya = new DefaultTableModel(
                new String[]{"Kategori", "Rencana", "Realisasi"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable tblJenisBiaya = new JTable(modelJenisBiaya);
        styleDashboardTable(tblJenisBiaya);

        JPanel chartCard = createChartCard();

        JScrollPane categoryScroll = createTableScrollPane(tblJenisBiaya, 185);
        JPanel categoryCard = createSectionCard("Anggaran per kategori",
                "Rencana dan realisasi setiap jenis biaya", categoryScroll);
        JPanel pieCard = createSectionCard("Komposisi RAB per kegiatan",
                "Biaya rancangan gabungan berdasarkan kegiatan", pieChartPanel);
        JPanel middleRow = new JPanel(new GridLayout(1, 2, 12, 0));
        middleRow.setOpaque(false);
        middleRow.add(categoryCard);
        middleRow.add(pieCard);

        JScrollPane activityScroll = createTableScrollPane(tblKegiatan, 170);
        JPanel activityCard = createSectionCard("Ringkasan kegiatan",
                "Rekap anggaran berdasarkan kegiatan", activityScroll);

        DashboardContent content = new DashboardContent();
        addSection(content, createDashboardHeader());
        addSection(content, cardsPanel);
        addSection(content, chartCard);
        addSection(content, middleRow);
        addSection(content, activityCard);

        JScrollPane dashboardScroll = new JScrollPane(content);
        dashboardScroll.setBorder(null);
        dashboardScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        dashboardScroll.getVerticalScrollBar().setUnitIncrement(16);
        dashboardScroll.getViewport().setBackground(UiStyle.CANVAS);
        add(dashboardScroll, BorderLayout.CENTER);
    }

    private JPanel createSummaryCard(String title, JLabel valueLabel, Color accent) {
        JPanel card = UiStyle.card(title, valueLabel, accent);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(3, 0, 0, 0, accent), UiStyle.cardBorder()));
        return card;
    }

    private JPanel createSectionCard(String title, String subtitle, JComponent content) {
        JPanel card = new JPanel(new BorderLayout(0, 10));
        card.setBackground(UiStyle.WHITE);
        card.setBorder(UiStyle.cardBorder());
        JPanel heading = new JPanel(new BorderLayout(0, 4));
        heading.setOpaque(false);
        heading.add(UiStyle.title(title, 16), BorderLayout.NORTH);
        JLabel description = new JLabel(subtitle);
        description.setForeground(UiStyle.MUTED);
        description.setFont(description.getFont().deriveFont(11f));
        heading.add(description, BorderLayout.CENTER);
        card.add(heading, BorderLayout.NORTH);
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private JPanel createChartCard() {
        JPanel card = new JPanel(new BorderLayout(0, 10));
        card.setBackground(UiStyle.WHITE);
        card.setBorder(UiStyle.cardBorder());

        JPanel heading = new JPanel(new BorderLayout(10, 0));
        heading.setOpaque(false);
        JPanel titleGroup = new JPanel(new BorderLayout(0, 4));
        titleGroup.setOpaque(false);
        titleGroup.add(UiStyle.title("Perbandingan anggaran", 16), BorderLayout.NORTH);
        JLabel description = new JLabel("Rencana dan realisasi per kegiatan");
        description.setForeground(UiStyle.MUTED);
        description.setFont(description.getFont().deriveFont(11f));
        titleGroup.add(description, BorderLayout.CENTER);
        heading.add(titleGroup, BorderLayout.WEST);

        JPanel legend = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        legend.setOpaque(false);
        legend.add(createLegendItem("Rencana", UiStyle.ACCENT_DARK));
        legend.add(createLegendItem("Realisasi", UiStyle.GREEN));
        heading.add(legend, BorderLayout.EAST);

        card.add(heading, BorderLayout.NORTH);
        card.add(grafikPanel, BorderLayout.CENTER);
        return card;
    }

    private JPanel createLegendItem(String text, Color color) {
        JPanel item = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        item.setOpaque(false);
        JLabel marker = new JLabel("●");
        marker.setForeground(color);
        marker.setFont(marker.getFont().deriveFont(10f));
        JLabel label = new JLabel(text);
        label.setForeground(UiStyle.MUTED);
        label.setFont(label.getFont().deriveFont(10f));
        item.add(marker);
        item.add(label);
        return item;
    }

    private JPanel createDashboardHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);
        header.add(UiStyle.title("Dashboard", 26), BorderLayout.WEST);

        UiStyle.styleButton(btnExportWord, false);
        UiStyle.styleButton(btnExportExcel, false);
        btnExportWord.addActionListener(event -> eksporDashboardUtama(true));
        btnExportExcel.addActionListener(event -> eksporDashboardUtama(false));

        JPanel tombolEkspor = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        tombolEkspor.setOpaque(false);
        tombolEkspor.add(btnExportWord);
        tombolEkspor.add(btnExportExcel);
        header.add(tombolEkspor, BorderLayout.EAST);
        return header;
    }

    private JScrollPane createTableScrollPane(JTable table, int preferredHeight) {
        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(null);
        scrollPane.setPreferredSize(new Dimension(600, preferredHeight));
        scrollPane.getViewport().setBackground(UiStyle.WHITE);
        return scrollPane;
    }

    private void styleDashboardTable(JTable table) {
        UiStyle.styleTable(table);
        table.setRowHeight(29);
        table.setFont(table.getFont().deriveFont(12f));
        table.getTableHeader().setPreferredSize(new Dimension(table.getTableHeader().getPreferredSize().width, 30));
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD, 10f));
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
    }

    private void eksporDashboardUtama(boolean word) {
        String extension = word ? ".docx" : ".xlsx";
        String periodeLaporan = namaPeriode;
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Simpan Laporan " + (word ? "Word" : "Excel"));
        chooser.setSelectedFile(new File(LaporanEksporService.namaFileLaporanPeriode(periodeLaporan) + extension));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith(extension)) {
            file = new File(file.getParentFile(), file.getName() + extension);
        }
        if (file.exists() && JOptionPane.showConfirmDialog(this,
                "File sudah ada. Apakah ingin menggantinya?", "Konfirmasi Simpan",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            return;
        }

        File tujuan = file;
        List<RekapRow> kegiatan = List.copyOf(listKegiatan);
        List<RekapRow> jenisBiaya = List.copyOf(listJenisBiaya);
        btnExportWord.setEnabled(false);
        btnExportExcel.setEnabled(false);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                if (word) {
                    laporanEksporService.eksporDashboardUtamaWord(tujuan.toPath(), kegiatan, jenisBiaya,
                            periodeLaporan);
                } else {
                    laporanEksporService.eksporDashboardUtamaExcel(tujuan.toPath(), kegiatan, jenisBiaya,
                            periodeLaporan);
                }
                return null;
            }

            @Override
            protected void done() {
                btnExportWord.setEnabled(true);
                btnExportExcel.setEnabled(true);
                try {
                    get();
                    JOptionPane.showMessageDialog(DashboardPanel.this,
                            "Laporan berhasil disimpan:\n" + tujuan.getAbsolutePath(),
                            "Ekspor Berhasil", JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    JOptionPane.showMessageDialog(DashboardPanel.this, "Proses ekspor terhenti.",
                            "Ekspor Gagal", JOptionPane.ERROR_MESSAGE);
                } catch (ExecutionException ex) {
                    Throwable penyebab = ex.getCause();
                    String pesan = penyebab instanceof IOException
                            ? penyebab.getMessage() : "Terjadi kesalahan saat membuat laporan.";
                    JOptionPane.showMessageDialog(DashboardPanel.this, pesan,
                            "Ekspor Gagal", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void addSection(JPanel content, JComponent section) {
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        section.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        content.add(section);
        content.add(Box.createVerticalStrut(12));
    }

    public void setPeriodeId(Integer periodeId) {
        this.periodeId = periodeId;
    }

    public void setNamaPeriode(String namaPeriode) {
        this.namaPeriode = namaPeriode;
    }

    public void refreshData() {
        try {
            int periodeTerpilih = periodeId == null ? -1 : periodeId;
            BigDecimal[] gabungan = rekapDAO.getRekapSemuaBiayaGabungan(periodeTerpilih);
            lblTotalRencana.setText(FormatUtil.formatRupiah(gabungan[0]));
            lblTotalRealisasi.setText(FormatUtil.formatRupiah(gabungan[1]));
            lblPersentaseRealisasi.setText(formatPersentaseRealisasi(gabungan[1], gabungan[0]));
            lblTotalSelisih.setText(FormatUtil.formatRupiah(gabungan[2]));

            listKegiatan = rekapDAO.getRekapBerdasarkanKegiatan(periodeTerpilih);
            modelKegiatan.setRowCount(0);
            for (RekapRow row : listKegiatan) {
                modelKegiatan.addRow(new Object[]{
                        row.getLabel(),
                        row.getInfoTambahan(),
                        FormatUtil.formatRupiah(row.getTotalRencana()),
                        FormatUtil.formatRupiah(row.getTotalRealisasi()),
                        FormatUtil.formatRupiah(row.getSelisih())
                });
            }

            listJenisBiaya = rekapDAO.getRekapBerdasarkanJenisBiaya(periodeTerpilih);
            pieChartPanel.setData(listKegiatan);
            modelJenisBiaya.setRowCount(0);
            for (RekapRow row : listJenisBiaya) {
                modelJenisBiaya.addRow(new Object[]{
                        row.getLabel(),
                        FormatUtil.formatRupiah(row.getTotalRencana()),
                        FormatUtil.formatRupiah(row.getTotalRealisasi())
                });
            }

            grafikPanel.setData(listKegiatan, "");
        } catch (SQLException e) {
            listKegiatan = Collections.emptyList();
            listJenisBiaya = Collections.emptyList();
            modelKegiatan.setRowCount(0);
            modelJenisBiaya.setRowCount(0);
            lblTotalRencana.setText(FormatUtil.formatRupiah(BigDecimal.ZERO));
            lblTotalRealisasi.setText(FormatUtil.formatRupiah(BigDecimal.ZERO));
            lblPersentaseRealisasi.setText(formatPersentaseRealisasi(BigDecimal.ZERO, BigDecimal.ZERO));
            lblTotalSelisih.setText(FormatUtil.formatRupiah(BigDecimal.ZERO));
            pieChartPanel.setData(listKegiatan);
            grafikPanel.setData(listKegiatan, "");
            JOptionPane.showMessageDialog(this, "Gagal memuat data dashboard: " + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static class DashboardContent extends JPanel implements Scrollable {
        DashboardContent() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return Math.max(16, orientation == SwingConstants.VERTICAL
                    ? visibleRect.height - 16 : visibleRect.width - 16);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private String formatPersentaseRealisasi(BigDecimal realisasi, BigDecimal rencana) {
        if (rencana.signum() == 0) {
            return "0% dari RAB";
        }

        BigDecimal persentase = realisasi.multiply(BigDecimal.valueOf(100))
                .divide(rencana, 1, RoundingMode.HALF_UP);
        NumberFormat formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"));
        formatter.setMaximumFractionDigits(1);
        formatter.setMinimumFractionDigits(0);
        return formatter.format(persentase) + "% dari RAB";
    }
}

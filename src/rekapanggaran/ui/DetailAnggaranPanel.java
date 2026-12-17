package rekapanggaran.ui;

import rekapanggaran.dao.RealisasiDAO;
import rekapanggaran.dao.RekapDAO;
import rekapanggaran.dao.RencanaDAO;
import rekapanggaran.model.ItemAnggaran;
import rekapanggaran.model.Kegiatan;
import rekapanggaran.model.RekapRow;
import rekapanggaran.model.SelisihItem;
import rekapanggaran.service.AnggaranService;
import rekapanggaran.service.FormatUtil;
import rekapanggaran.service.LaporanEksporService;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellEditor;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DetailAnggaranPanel extends JPanel {
    private static final Logger LOGGER = Logger.getLogger(DetailAnggaranPanel.class.getName());

    private final RencanaDAO rencanaDAO = new RencanaDAO();
    private final RealisasiDAO realisasiDAO = new RealisasiDAO();
    private final RekapDAO rekapDAO = new RekapDAO();
    private final LaporanEksporService laporanEksporService = new LaporanEksporService();
    private final Runnable onDataChanged;
    private final boolean dashboardOnly;

    private Kegiatan currentKegiatan;
    private String namaPeriode;
    private final JLabel lblHeaderKegiatan = new JLabel("Kegiatan: -");
    private final JButton btnExportWord = new JButton("Export Word");
    private final JButton btnExportExcel = new JButton("Export Excel");
    private String activeSection = "DASHBOARD";

    private final AnggaranSubTab tabRencana;
    private final AnggaranSubTab tabRealisasi;
    private final DefaultTableModel modelSelisih;
    private final JLabel lblTanggalKegiatan = new JLabel("-");
    private final JLabel lblDetailRencana = new JLabel("Rp 0");
    private final JLabel lblDetailRealisasi = new JLabel("Rp 0");
    private final JLabel lblPersentaseRealisasi = new JLabel("0% dari RAB");
    private final JLabel lblDetailSelisih = new JLabel("Rp 0");
    private final JLabel lblSelisihKeseluruhan = new JLabel("Rp 0");
    private final GrafikPerbandinganPanel grafikSelisih = new GrafikPerbandinganPanel();
    private final CardLayout sectionLayout = new CardLayout();
    private final JPanel sectionPanel = new JPanel(sectionLayout);

    public DetailAnggaranPanel(Runnable onBack) {
        this(onBack, () -> { }, false);
    }

    public DetailAnggaranPanel(Runnable onBack, Runnable onDataChanged) {
        this(onBack, onDataChanged, false);
    }

    public DetailAnggaranPanel(Runnable onBack, Runnable onDataChanged, boolean dashboardOnly) {
        this.onDataChanged = onDataChanged != null ? onDataChanged : () -> { };
        this.dashboardOnly = dashboardOnly;
        setLayout(new BorderLayout(10, 10));
        setBackground(UiStyle.CANVAS);
        setBorder(BorderFactory.createEmptyBorder(30, 30, 28, 30));

        // Header Kegiatan
        JPanel topBar = new JPanel(new BorderLayout(10, 0));
        JButton btnKembali = new JButton("Kembali ke kegiatan");
        UiStyle.styleButton(btnKembali, false);
        btnKembali.addActionListener(e -> onBack.run());
        btnKembali.setVisible(!dashboardOnly);

        UiStyle.styleButton(btnExportWord, false);
        UiStyle.styleButton(btnExportExcel, false);
        btnExportWord.setVisible(false);
        btnExportExcel.setVisible(false);
        btnExportWord.addActionListener(e -> eksporLaporan(true));
        btnExportExcel.addActionListener(e -> eksporLaporan(false));
        JPanel exportButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        exportButtons.setOpaque(false);
        exportButtons.add(btnExportWord);
        exportButtons.add(btnExportExcel);

        lblHeaderKegiatan.setFont(new Font("SansSerif", Font.BOLD, 28));
        lblHeaderKegiatan.setForeground(UiStyle.INK);
        topBar.add(btnKembali, BorderLayout.WEST);
        topBar.add(lblHeaderKegiatan, BorderLayout.CENTER);
        topBar.add(exportButtons, BorderLayout.EAST);

        // Tampilan Dashboard, RAB, dan Realisasi
        tabRencana = new AnggaranSubTab(true);
        tabRealisasi = new AnggaranSubTab(false);

        modelSelisih = new DefaultTableModel(
                new String[]{"Kategori", "Rencana", "Realisasi", "Selisih"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable tblSelisih = new JTable(modelSelisih);
        UiStyle.styleTable(tblSelisih);
        tblSelisih.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        JPanel dashboard = createActivityDashboard(tblSelisih);
        sectionPanel.setOpaque(false);
        sectionPanel.add(dashboard, "DASHBOARD");
        if (!dashboardOnly) {
            sectionPanel.add(tabRencana, "RENCANA");
            sectionPanel.add(tabRealisasi, "REALISASI");
        }

        add(topBar, BorderLayout.NORTH);
        add(sectionPanel, BorderLayout.CENTER);
    }

    private JPanel createActivityDashboard(JTable differenceTable) {
        JPanel dashboard = new JPanel(new GridBagLayout());
        dashboard.setOpaque(false);

        JPanel summaryCards = new JPanel(new GridLayout(1, 4, 0, 0));
        summaryCards.setBackground(UiStyle.WHITE);
        summaryCards.setBorder(UiStyle.cardBorder());
        summaryCards.add(createSummaryCell("Tanggal kegiatan", lblTanggalKegiatan, null, false));
        summaryCards.add(createSummaryCell("Total RAB", lblDetailRencana, null, true));
        summaryCards.add(createSummaryCell("Total realisasi", lblDetailRealisasi, lblPersentaseRealisasi, true));
        summaryCards.add(createSummaryCell("Selisih", lblDetailSelisih, null, true));

        grafikSelisih.setPreferredSize(new Dimension(450, 220));
        grafikSelisih.setHorizontalBars(true);
        grafikSelisih.setBorder(null);
        JPanel chartCard = new JPanel(new BorderLayout(0, 10));
        chartCard.setBackground(UiStyle.WHITE);
        chartCard.setBorder(UiStyle.cardBorder());
        chartCard.add(createChartHeading(), BorderLayout.NORTH);
        chartCard.add(grafikSelisih, BorderLayout.CENTER);

        JPanel tableCard = new JPanel(new BorderLayout(0, 10));
        tableCard.setBackground(UiStyle.WHITE);
        tableCard.setBorder(UiStyle.cardBorder());
        tableCard.add(createCardHeading("Selisih per kategori", "Rencana dikurangi realisasi"), BorderLayout.NORTH);
        differenceTable.setPreferredScrollableViewportSize(new Dimension(450, 180));
        JScrollPane tableScroll = new JScrollPane(differenceTable);
        tableScroll.setBorder(null);
        JPanel tableContent = new JPanel(new BorderLayout());
        tableContent.setBackground(UiStyle.WHITE);
        tableContent.add(tableScroll, BorderLayout.CENTER);
        JPanel totalFooter = new JPanel(new BorderLayout(12, 0));
        totalFooter.setBackground(new Color(249, 249, 246));
        totalFooter.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UiStyle.LINE),
                BorderFactory.createEmptyBorder(12, 10, 12, 10)
        ));
        JLabel totalLabel = new JLabel("Selisih keseluruhan");
        totalLabel.setForeground(UiStyle.MUTED);
        totalLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        lblSelisihKeseluruhan.setHorizontalAlignment(SwingConstants.RIGHT);
        lblSelisihKeseluruhan.setForeground(UiStyle.INK);
        lblSelisihKeseluruhan.setFont(lblSelisihKeseluruhan.getFont().deriveFont(Font.BOLD, 15f));
        totalFooter.add(totalLabel, BorderLayout.CENTER);
        totalFooter.add(lblSelisihKeseluruhan, BorderLayout.EAST);
        tableContent.add(totalFooter, BorderLayout.SOUTH);
        tableCard.add(tableContent, BorderLayout.CENTER);
        JPanel lower = new JPanel(new GridLayout(1, 2, 14, 0));
        lower.setOpaque(false);
        lower.add(chartCard);
        lower.add(tableCard);

        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 0;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(0, 0, 14, 0);
        dashboard.add(summaryCards, constraints);

        constraints.gridy = 1;
        constraints.weighty = 1;
        constraints.fill = GridBagConstraints.BOTH;
        constraints.insets = new Insets(0, 0, 0, 0);
        dashboard.add(lower, constraints);
        return dashboard;
    }

    private JPanel createSummaryCell(String title, JLabel value, JLabel trailing, boolean separator) {
        JPanel cell = new JPanel(new BorderLayout(0, 8));
        cell.setOpaque(false);
        cell.setBorder(BorderFactory.createCompoundBorder(
                separator ? BorderFactory.createMatteBorder(0, 1, 0, 0, UiStyle.LINE)
                        : BorderFactory.createEmptyBorder(),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));

        JPanel heading = new JPanel(new BorderLayout(6, 0));
        heading.setOpaque(false);
        JLabel titleLabel = new JLabel(title);
        titleLabel.setForeground(UiStyle.MUTED);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.PLAIN, 12f));
        heading.add(titleLabel, BorderLayout.WEST);
        if (trailing != null) {
            trailing.setForeground(UiStyle.GREEN);
            trailing.setFont(trailing.getFont().deriveFont(Font.BOLD, 11f));
            trailing.setHorizontalAlignment(SwingConstants.RIGHT);
            heading.add(trailing, BorderLayout.EAST);
        }

        value.setForeground(UiStyle.INK);
        value.setFont(value.getFont().deriveFont(Font.BOLD, 20f));
        cell.add(heading, BorderLayout.NORTH);
        cell.add(value, BorderLayout.CENTER);
        return cell;
    }

    private JPanel createCardHeading(String title, String subtitle) {
        JPanel heading = new JPanel(new BorderLayout(0, 4));
        heading.setOpaque(false);
        heading.add(UiStyle.title(title, 16), BorderLayout.NORTH);
        JLabel description = new JLabel(subtitle);
        description.setForeground(UiStyle.MUTED);
        description.setFont(description.getFont().deriveFont(Font.PLAIN, 12f));
        heading.add(description, BorderLayout.CENTER);
        return heading;
    }

    private JPanel createChartHeading() {
        JPanel heading = new JPanel(new BorderLayout(0, 8));
        heading.setOpaque(false);
        heading.add(createCardHeading("Rencana dan realisasi", "Perbandingan berdasarkan kategori biaya"), BorderLayout.NORTH);

        JPanel legend = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        legend.setOpaque(false);
        legend.add(createLegendItem(UiStyle.ACCENT_DARK, "Rencana"));
        legend.add(createLegendItem(UiStyle.GREEN, "Realisasi"));
        heading.add(legend, BorderLayout.CENTER);
        return heading;
    }

    private JPanel createLegendItem(Color color, String text) {
        JPanel item = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        item.setOpaque(false);
        JPanel marker = new JPanel();
        marker.setBackground(color);
        marker.setPreferredSize(new Dimension(9, 9));
        item.add(marker);
        JLabel label = new JLabel(text);
        label.setForeground(UiStyle.MUTED);
        label.setFont(label.getFont().deriveFont(Font.PLAIN, 11f));
        item.add(label);
        return item;
    }

    public void showSection(String section) {
        if (dashboardOnly && !"DASHBOARD".equals(section)) section = "DASHBOARD";
        activeSection = section;
        sectionLayout.show(sectionPanel, section);
        aturVisibilitasTombolEkspor();
        if ("DASHBOARD".equals(section)) loadSelisih();
    }

    public void setKegiatan(Kegiatan kegiatan) {
        setKegiatan(kegiatan, null);
    }

    public void setKegiatan(Kegiatan kegiatan, String namaPeriode) {
        this.currentKegiatan = kegiatan;
        this.namaPeriode = namaPeriode;
        lblHeaderKegiatan.setText(kegiatan.getNamaKegiatan());
        aturVisibilitasTombolEkspor();
        if (!dashboardOnly) {
            tabRencana.onKegiatanChanged();
            tabRealisasi.onKegiatanChanged();
        }
        loadSelisih();
    }

    private void aturVisibilitasTombolEkspor() {
        boolean tampil = !dashboardOnly && currentKegiatan != null && "DASHBOARD".equals(activeSection);
        btnExportWord.setVisible(tampil);
        btnExportExcel.setVisible(tampil);
    }

    private void eksporLaporan(boolean word) {
        if (currentKegiatan == null) return;

        Kegiatan kegiatan = currentKegiatan;
        String periodeLaporan = namaPeriode;
        String extension = word ? ".docx" : ".xlsx";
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
        btnExportWord.setEnabled(false);
        btnExportExcel.setEnabled(false);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                List<ItemAnggaran> rencana = rencanaDAO.findByKegiatan(kegiatan.getId(), "", "Semua");
                List<ItemAnggaran> realisasi = realisasiDAO.findByKegiatan(kegiatan.getId(), "", "Semua");
                if (word) {
                    laporanEksporService.eksporWord(tujuan.toPath(), kegiatan, rencana, realisasi, periodeLaporan);
                } else {
                    laporanEksporService.eksporExcel(tujuan.toPath(), kegiatan, rencana, realisasi, periodeLaporan);
                }
                return null;
            }

            @Override
            protected void done() {
                btnExportWord.setEnabled(true);
                btnExportExcel.setEnabled(true);
                try {
                    get();
                    JOptionPane.showMessageDialog(DetailAnggaranPanel.this,
                            "Laporan berhasil disimpan:\n" + tujuan.getAbsolutePath(),
                            "Ekspor Berhasil", JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    JOptionPane.showMessageDialog(DetailAnggaranPanel.this, "Proses ekspor terhenti.",
                            "Ekspor Gagal", JOptionPane.ERROR_MESSAGE);
                } catch (ExecutionException ex) {
                    Throwable penyebab = ex.getCause();
                    String pesan = penyebab instanceof SQLException || penyebab instanceof IOException
                            ? penyebab.getMessage() : "Terjadi kesalahan saat membuat laporan.";
                    JOptionPane.showMessageDialog(DetailAnggaranPanel.this, pesan,
                            "Ekspor Gagal", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void loadSelisih() {
        if (currentKegiatan == null) return;
        try {
            List<SelisihItem> list = rekapDAO.getSelisihPerKegiatan(currentKegiatan.getId());
            modelSelisih.setRowCount(0);
            BigDecimal sumRencana = BigDecimal.ZERO;
            BigDecimal sumRealisasi = BigDecimal.ZERO;

            for (SelisihItem item : list) {
                sumRencana = sumRencana.add(item.getTotalRencana());
                sumRealisasi = sumRealisasi.add(item.getTotalRealisasi());
                modelSelisih.addRow(new Object[]{
                        item.getKategoriBiaya(),
                        FormatUtil.formatRupiah(item.getTotalRencana()),
                        FormatUtil.formatRupiah(item.getTotalRealisasi()),
                        FormatUtil.formatRupiah(item.getSelisih())
                });
            }

            BigDecimal totalSelisih = sumRencana.subtract(sumRealisasi);
            if (currentKegiatan.getTanggalKegiatan() != null) {
                lblTanggalKegiatan.setText(currentKegiatan.getTanggalKegiatan().format(
                        DateTimeFormatter.ofPattern("dd MMM uuuu", Locale.forLanguageTag("id-ID"))));
            } else {
                lblTanggalKegiatan.setText("-");
            }
            lblDetailRencana.setText(FormatUtil.formatRupiah(sumRencana));
            lblDetailRealisasi.setText(FormatUtil.formatRupiah(sumRealisasi));
            lblPersentaseRealisasi.setText(formatPersentaseRealisasi(sumRealisasi, sumRencana));
            lblDetailSelisih.setText(FormatUtil.formatRupiah(totalSelisih));
            lblSelisihKeseluruhan.setText(FormatUtil.formatRupiah(totalSelisih));
            List<RekapRow> chartRows = new ArrayList<>();
            for (SelisihItem item : list) {
                chartRows.add(new RekapRow(
                        item.getKategoriBiaya(), "", item.getTotalRencana(), item.getTotalRealisasi(), item.getSelisih()
                ));
            }
            grafikSelisih.setData(chartRows, "Rencana vs Realisasi per Kategori");
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Gagal menghitung selisih: " + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
        }
    }

    private String formatPersentaseRealisasi(BigDecimal totalRealisasi, BigDecimal totalRencana) {
        BigDecimal percentage = FormatUtil.persentaseRealisasi(totalRealisasi, totalRencana, 1);
        DecimalFormat format = new DecimalFormat("0.#",
                DecimalFormatSymbols.getInstance(Locale.forLanguageTag("id-ID")));
        return format.format(percentage) + "% dari RAB";
    }

    private void tampilkanPratinjauFoto(String buktiFotoPath) {
        if (buktiFotoPath == null || buktiFotoPath.isBlank()) {
            JOptionPane.showMessageDialog(this, "Belum ada foto bukti untuk realisasi ini.",
                    "Foto Bukti", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        try {
            Path path = AnggaranService.resolveBuktiFotoPath(buktiFotoPath);
            if (path == null || !Files.isRegularFile(path) || !Files.isReadable(path)) {
                JOptionPane.showMessageDialog(this, "File foto bukti tidak ditemukan atau tidak dapat dibaca:\n"
                                + buktiFotoPath,
                        "Foto Bukti Tidak Tersedia", JOptionPane.WARNING_MESSAGE);
                return;
            }

            BufferedImage gambar = javax.imageio.ImageIO.read(path.toFile());
            if (gambar == null) {
                JOptionPane.showMessageDialog(this, "File bukti tidak dapat dimuat sebagai gambar.",
                        "Foto Bukti Tidak Valid", JOptionPane.WARNING_MESSAGE);
                return;
            }

            Dimension ukuranLayar = Toolkit.getDefaultToolkit().getScreenSize();
            int lebarTersedia = Math.max(1, Math.min(1200, ukuranLayar.width - 80));
            int tinggiTersedia = Math.max(1, Math.min(800, ukuranLayar.height - 140));
            double skala = Math.min(1.0, Math.min(lebarTersedia / (double) gambar.getWidth(),
                    tinggiTersedia / (double) gambar.getHeight()));
            int lebar = Math.max(1, (int) Math.round(gambar.getWidth() * skala));
            int tinggi = Math.max(1, (int) Math.round(gambar.getHeight() * skala));
            Image gambarPratinjau = skala < 1.0
                    ? gambar.getScaledInstance(lebar, tinggi, Image.SCALE_SMOOTH)
                    : gambar;

            JLabel labelGambar = new JLabel(new ImageIcon(gambarPratinjau));
            labelGambar.setHorizontalAlignment(SwingConstants.CENTER);
            JScrollPane pratinjau = new JScrollPane(labelGambar);
            pratinjau.setPreferredSize(new Dimension(
                    Math.min(lebarTersedia, Math.max(360, lebar + 24)),
                    Math.min(tinggiTersedia, Math.max(260, tinggi + 24))));
            JOptionPane.showMessageDialog(this, pratinjau, "Pratinjau Foto Bukti", JOptionPane.PLAIN_MESSAGE);
        } catch (IOException | RuntimeException ex) {
            JOptionPane.showMessageDialog(this, "Gagal memuat foto bukti: " + ex.getMessage(),
                    "Foto Bukti Tidak Dapat Dibuka", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void aturKolomNomor(JTable tbl) {
        if (tbl.getColumnModel().getColumnCount() == 0) return;

        var colNo = tbl.getColumnModel().getColumn(0);
        colNo.setMinWidth(45);
        colNo.setPreferredWidth(55);
        colNo.setMaxWidth(65);
        colNo.setResizable(false);

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        colNo.setCellRenderer(centerRenderer);

        DefaultTableCellRenderer headerRenderer = new DefaultTableCellRenderer();
        headerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        headerRenderer.setBackground(tbl.getTableHeader().getBackground());
        headerRenderer.setForeground(tbl.getTableHeader().getForeground());
        headerRenderer.setFont(tbl.getTableHeader().getFont());
        headerRenderer.setBorder(UIManager.getBorder("TableHeader.cellBorder"));
        colNo.setHeaderRenderer(headerRenderer);
    }

    private class AnggaranSubTab extends JPanel {
        private final boolean isRencana;

        private final JTextField txtKeterangan = new JTextField(18);
        private final JTextField txtTanggalTransaksi = new JTextField(LocalDate.now().toString(), 12);
        private final JTextField txtBuktiFoto = new JTextField("Tidak ada foto bukti", 16);
        private final JComboBox<String> cmbKategori = new JComboBox<>(
                AnggaranService.KATEGORI_BIAYA_VALID.toArray(String[]::new));
        private final JTextField txtUnit = new JTextField(10);
        private final JTextField txtVolume = new JTextField(10);
        private final JTextField txtHargaSatuan = new JTextField(12);
        private final JTextField txtJumlahAuto = new JTextField("Rp 0", 14);

        private final JTextField txtCari = new JTextField(18);
        private final JComboBox<String> cmbFilterKategori = new JComboBox<>();

        private final DefaultTableModel tableModel;
        private final JTable table;
        private final JLabel lblTotalSubTab = new JLabel("Total: Rp 0");

        private List<ItemAnggaran> items = new ArrayList<>();
        private Integer selectedItemId = null;
        private File fileBuktiFotoDipilih;
        private String buktiFotoPathTerpilih;

        public AnggaranSubTab(boolean isRencana) {
            this.isRencana = isRencana;
            setLayout(new BorderLayout(10, 10));
            setBackground(UiStyle.CANVAS);
            setBorder(BorderFactory.createEmptyBorder(18, 0, 0, 0));

            txtJumlahAuto.setEditable(false);
            txtJumlahAuto.setFocusable(false);
            txtJumlahAuto.setFont(txtJumlahAuto.getFont().deriveFont(Font.BOLD));
            cmbKategori.setEditable(false);
            txtBuktiFoto.setEditable(false);
            txtBuktiFoto.setFocusable(false);

            // Form disusun sesuai alur pengisian item anggaran.
            JPanel formPanel = new JPanel(new GridBagLayout());
            formPanel.setBackground(UiStyle.WHITE);
            formPanel.setBorder(BorderFactory.createCompoundBorder(
                    UiStyle.cardBorder(), BorderFactory.createEmptyBorder(13, 15, 13, 15)
            ));
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(6, 7, 6, 7);
            gbc.fill = GridBagConstraints.HORIZONTAL;

            // Baris 1: Keterangan
            gbc.gridy = 0;
            gbc.gridx = 0; gbc.weightx = 0;
            formPanel.add(new JLabel("Keterangan:"), gbc);
            gbc.gridx = 1; gbc.gridwidth = 3; gbc.weightx = 1.0;
            formPanel.add(txtKeterangan, gbc);

            int rowOffset = 0;
            if (!isRencana) {
                JButton btnPilihFoto = new JButton("Pilih Foto");
                JButton btnHapusFoto = new JButton("×");
                btnHapusFoto.setToolTipText("Hapus bukti foto dari form");
                btnHapusFoto.setMargin(new Insets(2, 8, 2, 8));
                JPanel panelFoto = new JPanel(new BorderLayout(6, 0));
                JPanel panelAksiFoto = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
                panelFoto.setOpaque(false);
                panelAksiFoto.setOpaque(false);
                panelFoto.add(txtBuktiFoto, BorderLayout.CENTER);
                panelAksiFoto.add(btnHapusFoto);
                panelAksiFoto.add(btnPilihFoto);
                panelFoto.add(panelAksiFoto, BorderLayout.EAST);
                btnPilihFoto.addActionListener(e -> pilihFotoBukti());
                btnHapusFoto.addActionListener(e -> hapusFotoBukti());

                gbc.gridy = 1; gbc.gridwidth = 1;
                gbc.gridx = 0; gbc.weightx = 0;
                formPanel.add(new JLabel("Tanggal Transaksi (YYYY-MM-DD):"), gbc);
                gbc.gridx = 1; gbc.weightx = 1.0;
                formPanel.add(txtTanggalTransaksi, gbc);
                gbc.gridx = 2; gbc.weightx = 0;
                formPanel.add(new JLabel("Bukti Foto:"), gbc);
                gbc.gridx = 3; gbc.weightx = 1.0;
                formPanel.add(panelFoto, gbc);
                rowOffset = 1;
            }

            // Baris 2: Kategori dan unit
            gbc.gridy = 1 + rowOffset; gbc.gridwidth = 1;
            gbc.gridx = 0; gbc.weightx = 0;
            formPanel.add(new JLabel("Kategori Biaya:"), gbc);
            gbc.gridx = 1; gbc.weightx = 1.0;
            formPanel.add(cmbKategori, gbc);
            gbc.gridx = 2; gbc.weightx = 0;
            formPanel.add(new JLabel("Unit:"), gbc);
            gbc.gridx = 3; gbc.weightx = 1.0;
            formPanel.add(txtUnit, gbc);

            // Baris 3: Volume dan harga satuan
            gbc.gridy = 2 + rowOffset;
            gbc.gridx = 0; gbc.weightx = 0;
            formPanel.add(new JLabel("Volume:"), gbc);
            gbc.gridx = 1; gbc.weightx = 1.0;
            formPanel.add(txtVolume, gbc);
            gbc.gridx = 2; gbc.weightx = 0;
            formPanel.add(new JLabel("Harga Satuan:"), gbc);
            gbc.gridx = 3; gbc.weightx = 1.0;
            formPanel.add(txtHargaSatuan, gbc);

            // Baris 4: Pratinjau hitungan dan tombol
            JPanel btnBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
            btnBar.setOpaque(false);
            JButton btnTambah = new JButton("+ Tambah");
            JButton btnUbah = new JButton("Simpan Perubahan");
            JButton btnHapus = new JButton("Hapus");
            JButton btnReset = new JButton("Bersihkan Form");
            UiStyle.styleButton(btnTambah, false);
            UiStyle.styleButton(btnUbah, false);
            UiStyle.styleButton(btnHapus, false);
            UiStyle.styleButton(btnReset, false);
            btnBar.add(btnTambah);
            btnBar.add(btnUbah);
            btnBar.add(btnHapus);
            btnBar.add(btnReset);

            JPanel previewPanel = new JPanel(new BorderLayout(7, 0));
            previewPanel.setOpaque(false);
            previewPanel.add(new JLabel("Perkiraan jumlah:"), BorderLayout.WEST);
            previewPanel.add(txtJumlahAuto, BorderLayout.CENTER);
            gbc.gridx = 0; gbc.gridy = 3 + rowOffset; gbc.gridwidth = 2; gbc.weightx = 1.0;
            formPanel.add(previewPanel, gbc);
            gbc.gridx = 2; gbc.gridwidth = 2;
            formPanel.add(btnBar, gbc);

            // Filter & Tabel
            JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
            filterBar.setBackground(UiStyle.WHITE);
            cmbFilterKategori.addItem("Semua");
            for (String kat : AnggaranService.KATEGORI_BIAYA_VALID) {
                cmbFilterKategori.addItem(kat);
            }
            filterBar.add(new JLabel("Cari Item:"));
            filterBar.add(txtCari);
            filterBar.add(new JLabel("Filter Kategori:"));
            filterBar.add(cmbFilterKategori);

            String[] kolom = isRencana
                    ? new String[]{"No", "Keterangan", "Kategori Biaya", "Volume", "Unit", "Harga Satuan", "Jumlah"}
                    : new String[]{"No", "Keterangan", "Kategori Biaya", "Volume", "Unit", "Harga Satuan", "Jumlah", "Tanggal Transaksi", "Bukti Foto"};
            tableModel = new DefaultTableModel(kolom, 0) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    if (isRencana || column != 8 || row < 0 || row >= items.size()) return false;
                    String path = items.get(row).getBuktiFotoPath();
                    return path != null && !path.isBlank();
                }
            };
            table = new JTable(tableModel);
            UiStyle.styleTable(table);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            aturKolomNomor(table);
            if (!isRencana) {
                int kolomFoto = 8;
                table.getColumnModel().getColumn(7).setPreferredWidth(115);
                table.getColumnModel().getColumn(kolomFoto).setPreferredWidth(110);
                table.getColumnModel().getColumn(kolomFoto).setCellRenderer(new FotoBuktiRenderer());
                table.getColumnModel().getColumn(kolomFoto).setCellEditor(new FotoBuktiEditor());
            }

            JPanel centerArea = new JPanel(new BorderLayout(6, 6));
            centerArea.setBackground(UiStyle.WHITE);
            centerArea.setBorder(UiStyle.cardBorder());
            centerArea.add(filterBar, BorderLayout.NORTH);
            centerArea.add(new JScrollPane(table), BorderLayout.CENTER);

            lblTotalSubTab.setFont(new Font("SansSerif", Font.BOLD, 13));
            centerArea.add(lblTotalSubTab, BorderLayout.SOUTH);

            add(formPanel, BorderLayout.NORTH);
            add(centerArea, BorderLayout.CENTER);

            // Auto-hitung Jumlah = Volume * Harga Satuan
            DocumentListener autoCalcListener = new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { hitungPreviewJumlah(); }
                @Override public void removeUpdate(DocumentEvent e) { hitungPreviewJumlah(); }
                @Override public void changedUpdate(DocumentEvent e) { hitungPreviewJumlah(); }
            };
            txtVolume.getDocument().addDocumentListener(autoCalcListener);
            txtHargaSatuan.getDocument().addDocumentListener(autoCalcListener);

            // Navigasi Enter ke field berikutnya
            txtKeterangan.addActionListener(e -> txtUnit.requestFocusInWindow());
            txtUnit.addActionListener(e -> txtVolume.requestFocusInWindow());
            txtVolume.addActionListener(e -> txtHargaSatuan.requestFocusInWindow());
            txtHargaSatuan.addActionListener(e -> {
                if (selectedItemId == null) {
                    tambahItem();
                } else {
                    ubahItem();
                }
            });

            // Cari & Filter
            txtCari.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { loadItems(); }
                @Override public void removeUpdate(DocumentEvent e) { loadItems(); }
                @Override public void changedUpdate(DocumentEvent e) { loadItems(); }
            });
            cmbFilterKategori.addActionListener(e -> loadItems());

            // CRUD Actions
            btnTambah.addActionListener(e -> tambahItem());
            btnUbah.addActionListener(e -> ubahItem());
            btnHapus.addActionListener(e -> hapusItem());
            btnReset.addActionListener(e -> resetForm());

            table.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) {
                    pilihBaris();
                }
            });
        }

        public void onKegiatanChanged() {
            resetForm();
            if (currentKegiatan != null) {
                loadItems();
            }
        }

        private void hitungPreviewJumlah() {
            try {
                BigDecimal vol = new BigDecimal(txtVolume.getText().trim().replace(",", "."));
                BigDecimal harga = new BigDecimal(txtHargaSatuan.getText().trim().replace(",", "."));
                BigDecimal total = AnggaranService.hitungJumlah(vol, harga);
                txtJumlahAuto.setText(FormatUtil.formatRupiah(total));
            } catch (Exception e) {
                txtJumlahAuto.setText("Rp 0");
            }
        }

        private void loadItems() {
            if (currentKegiatan == null) return;
            try {
                String katFilter = cmbFilterKategori.getSelectedItem() != null
                        ? cmbFilterKategori.getSelectedItem().toString() : "Semua";
                items = isRencana
                        ? rencanaDAO.findByKegiatan(currentKegiatan.getId(), txtCari.getText(), katFilter)
                        : realisasiDAO.findByKegiatan(currentKegiatan.getId(), txtCari.getText(), katFilter);

                tableModel.setRowCount(0);
                int no = 1;
                BigDecimal grandTotal = BigDecimal.ZERO;

                for (ItemAnggaran item : items) {
                    grandTotal = grandTotal.add(item.getJumlah());
                    Object[] row = {
                            no++, item.getKeterangan(), item.getKategoriBiaya(),
                            FormatUtil.formatAngka(item.getVolume()), item.getUnit(),
                            FormatUtil.formatRupiah(item.getHargaSatuan()), FormatUtil.formatRupiah(item.getJumlah())
                    };
                    if (!isRencana) {
                        row = Arrays.copyOf(row, 9);
                        row[7] = item.getTanggalTransaksi() == null ? "-"
                                : item.getTanggalTransaksi().format(DateTimeFormatter.ofPattern("dd-MM-uuuu"));
                        row[8] = item.getBuktiFotoPath() == null || item.getBuktiFotoPath().isBlank()
                                ? "Tidak ada foto" : "Lihat Foto";
                    }
                    tableModel.addRow(row);
                }

                lblTotalSubTab.setText(
                        (isRencana ? "Total Rancangan Anggaran (RAB) Kegiatan Ini: " : "Total Realisasi Anggaran Kegiatan Ini: ")
                                + FormatUtil.formatRupiah(grandTotal)
                );
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Gagal memuat data item: " + e.getMessage(),
                        "Error Database", JOptionPane.ERROR_MESSAGE);
            }
        }

        private void pilihBaris() {
            int row = table.getSelectedRow();
            if (row >= 0 && row < items.size()) {
                ItemAnggaran item = items.get(row);
                selectedItemId = item.getId();
                txtKeterangan.setText(item.getKeterangan() != null ? item.getKeterangan() : "");
                if (!isRencana) {
                    fileBuktiFotoDipilih = null;
                    buktiFotoPathTerpilih = item.getBuktiFotoPath();
                    txtTanggalTransaksi.setText(item.getTanggalTransaksi() == null ? ""
                            : item.getTanggalTransaksi().toString());
                    txtBuktiFoto.setText(buktiFotoPathTerpilih == null || buktiFotoPathTerpilih.isBlank()
                            ? "Tidak ada foto bukti" : buktiFotoPathTerpilih);
                }
                cmbKategori.setSelectedItem(item.getKategoriBiaya());
                txtUnit.setText(item.getUnit());
                txtVolume.setText(item.getVolume().stripTrailingZeros().toPlainString());
                txtHargaSatuan.setText(item.getHargaSatuan().stripTrailingZeros().toPlainString());
                txtJumlahAuto.setText(FormatUtil.formatRupiah(item.getJumlah()));
            }
        }

        private void tambahItem() {
            if (currentKegiatan == null) return;
            try {
                String kat = cmbKategori.getSelectedItem() != null
                        ? cmbKategori.getSelectedItem().toString() : "";
                ItemAnggaran item = AnggaranService.validasiItemAnggaran(
                        currentKegiatan.getId(),
                        kat,
                        txtVolume.getText(),
                        txtUnit.getText(),
                        txtHargaSatuan.getText(),
                        "Rp",
                        txtKeterangan.getText()
                );
                if (isRencana) {
                    rencanaDAO.insert(item);
                } else {
                    simpanRealisasi(item, false);
                }
                resetForm();
                loadItems();
                loadSelisih();
                onDataChanged.run();
                JOptionPane.showMessageDialog(this, "Item anggaran berhasil ditambahkan.");
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Validasi Input", JOptionPane.WARNING_MESSAGE);
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Gagal memproses foto bukti: " + ex.getMessage(),
                        "Foto Bukti", JOptionPane.ERROR_MESSAGE);
            } catch (SQLException ex) {
                tampilkanKesalahanDatabase("menyimpan", ex);
            }
        }

        private void ubahItem() {
            if (selectedItemId == null) {
                JOptionPane.showMessageDialog(this, "Pilih baris item pada tabel terlebih dahulu untuk diubah.",
                        "Peringatan", JOptionPane.WARNING_MESSAGE);
                return;
            }
            try {
                String kat = cmbKategori.getSelectedItem() != null
                        ? cmbKategori.getSelectedItem().toString() : "";
                ItemAnggaran item = AnggaranService.validasiItemAnggaran(
                        currentKegiatan.getId(),
                        kat,
                        txtVolume.getText(),
                        txtUnit.getText(),
                        txtHargaSatuan.getText(),
                        "Rp",
                        txtKeterangan.getText()
                );
                item.setId(selectedItemId);
                if (isRencana) {
                    rencanaDAO.update(item);
                } else {
                    simpanRealisasi(item, true);
                }
                resetForm();
                loadItems();
                loadSelisih();
                onDataChanged.run();
                JOptionPane.showMessageDialog(this, "Item anggaran berhasil diperbarui.");
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Validasi Input", JOptionPane.WARNING_MESSAGE);
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Gagal memproses foto bukti: " + ex.getMessage(),
                        "Foto Bukti", JOptionPane.ERROR_MESSAGE);
            } catch (SQLException ex) {
                tampilkanKesalahanDatabase("mengubah", ex);
            }
        }

        private void hapusItem() {
            if (selectedItemId == null) {
                JOptionPane.showMessageDialog(this, "Pilih baris item pada tabel terlebih dahulu untuk dihapus.",
                        "Peringatan", JOptionPane.WARNING_MESSAGE);
                return;
            }
            int confirm = JOptionPane.showConfirmDialog(
                    this,
                    "Yakin ingin menghapus item ini? Data yang dihapus tidak dapat dikembalikan.",
                    "Konfirmasi Hapus Item",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );
            if (confirm == JOptionPane.YES_OPTION) {
                try {
                    if (isRencana) {
                        rencanaDAO.delete(selectedItemId);
                    } else {
                        realisasiDAO.delete(selectedItemId);
                    }
                    resetForm();
                    loadItems();
                    loadSelisih();
                    onDataChanged.run();
                    JOptionPane.showMessageDialog(this, "Item anggaran berhasil dihapus.");
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(this, "Gagal menghapus item: " + ex.getMessage(), "Error Database", JOptionPane.ERROR_MESSAGE);
                }
            }
        }

        private void tampilkanKesalahanDatabase(String tindakan, SQLException exception) {
            LOGGER.log(Level.SEVERE, "Gagal " + tindakan + " item anggaran.", exception);
            String pesan = pesanConstraintDatabase(exception);
            if (pesan == null) {
                pesan = "Gagal " + tindakan + " item anggaran karena masalah database. " +
                        "Silakan coba kembali atau hubungi administrator.";
            }
            JOptionPane.showMessageDialog(this, pesan, "Data Tidak Dapat Disimpan", JOptionPane.ERROR_MESSAGE);
        }

        private void resetForm() {
            selectedItemId = null;
            fileBuktiFotoDipilih = null;
            buktiFotoPathTerpilih = null;
            txtKeterangan.setText("");
            if (!isRencana) {
                txtTanggalTransaksi.setText(LocalDate.now().toString());
                txtBuktiFoto.setText("Tidak ada foto bukti");
            }
            cmbKategori.setSelectedIndex(0);
            txtUnit.setText("");
            txtVolume.setText("");
            txtHargaSatuan.setText("");
            txtJumlahAuto.setText("Rp 0");
            table.clearSelection();
            txtKeterangan.requestFocusInWindow();
        }

        private void pilihFotoBukti() {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Pilih Foto Bukti Nota/Kuitansi");
            chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
            chooser.setAcceptAllFileFilterUsed(false);
            chooser.setFileFilter(new FileNameExtensionFilter(
                    "File gambar (JPG, JPEG, PNG, GIF, BMP)", "jpg", "jpeg", "png", "gif", "bmp"));
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                fileBuktiFotoDipilih = chooser.getSelectedFile();
                txtBuktiFoto.setText(fileBuktiFotoDipilih.getAbsolutePath());
            }
        }

        private void hapusFotoBukti() {
            fileBuktiFotoDipilih = null;
            buktiFotoPathTerpilih = null;
            txtBuktiFoto.setText("Tidak ada foto bukti");
        }

        private void simpanRealisasi(ItemAnggaran item, boolean perubahan) throws SQLException, IOException {
            item.setTanggalTransaksi(AnggaranService.validasiTanggalTransaksi(txtTanggalTransaksi.getText()));
            String pathFotoBaru = null;
            if (fileBuktiFotoDipilih != null) {
                pathFotoBaru = AnggaranService.simpanBuktiFoto(fileBuktiFotoDipilih.toPath());
                item.setBuktiFotoPath(pathFotoBaru);
            } else {
                item.setBuktiFotoPath(perubahan ? buktiFotoPathTerpilih : null);
            }

            try {
                if (perubahan) {
                    realisasiDAO.update(item);
                } else {
                    realisasiDAO.insert(item);
                }
            } catch (SQLException | RuntimeException ex) {
                if (pathFotoBaru != null) {
                    try {
                        AnggaranService.hapusSalinanBuktiBaru(pathFotoBaru);
                    } catch (IOException cleanupError) {
                        ex.addSuppressed(cleanupError);
                    }
                }
                throw ex;
            }
        }

        private class FotoBuktiEditor extends AbstractCellEditor implements TableCellEditor {
            private final JButton tombol = new JButton("Lihat Foto");
            private String pathFoto;

            private FotoBuktiEditor() {
                tombol.addActionListener(e -> {
                    fireEditingStopped();
                    tampilkanPratinjauFoto(pathFoto);
                });
            }

            @Override
            public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected,
                                                         int row, int column) {
                int barisModel = table.convertRowIndexToModel(row);
                pathFoto = barisModel >= 0 && barisModel < items.size()
                        ? items.get(barisModel).getBuktiFotoPath() : null;
                return tombol;
            }

            @Override
            public Object getCellEditorValue() {
                return "Lihat Foto";
            }
        }
    }

    private static class FotoBuktiRenderer extends JButton implements TableCellRenderer {
        private FotoBuktiRenderer() {
            setOpaque(true);
            setFocusPainted(false);
            setMargin(new Insets(2, 5, 2, 5));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            String teks = value == null ? "Tidak ada foto" : value.toString();
            setText(teks);
            setEnabled("Lihat Foto".equals(teks));
            return this;
        }
    }

    static String pesanConstraintDatabase(SQLException exception) {
        for (SQLException current = exception; current != null; current = current.getNextException()) {
            String detail = current.getMessage() == null ? "" : current.getMessage().toLowerCase(Locale.ROOT);
            if (detail.contains("chk_rencana_volume_positif") || detail.contains("chk_realisasi_volume_positif")) {
                return "Volume harus lebih besar dari 0.";
            }
            if (detail.contains("chk_rencana_harga_nonnegatif") || detail.contains("chk_realisasi_harga_nonnegatif")) {
                return "Harga satuan tidak boleh bernilai negatif.";
            }
            if (detail.contains("chk_rencana_kategori_biaya") || detail.contains("chk_realisasi_kategori_biaya")) {
                return "Pilih kategori biaya yang tersedia: Gaji Upah, Perjalanan, Barang/Jasa, atau Bahan.";
            }
            if (current.getErrorCode() == 3105 || detail.contains("generated column")) {
                return "Jumlah dihitung otomatis dari volume dan harga satuan. Periksa kembali nilai tersebut.";
            }
            if (current.getErrorCode() == 3819) {
                return "Data ditolak oleh aturan integritas. Periksa volume, harga satuan, dan kategori biaya.";
            }
            String state = current.getSQLState();
            if (state != null && state.startsWith("23")) {
                return "Data ditolak oleh aturan integritas database. Periksa volume, harga satuan, kategori, dan kelengkapan data.";
            }
        }
        return null;
    }
}
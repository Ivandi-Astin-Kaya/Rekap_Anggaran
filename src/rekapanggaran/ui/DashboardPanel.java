package rekapanggaran.ui;

import rekapanggaran.dao.RekapDAO;
import rekapanggaran.model.RekapRow;
import rekapanggaran.service.FormatUtil;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;

public class DashboardPanel extends JPanel {
    private final RekapDAO rekapDAO = new RekapDAO();

    private final JLabel lblTotalRencana = new JLabel("Rp 0");
    private final JLabel lblTotalRealisasi = new JLabel("Rp 0");
    private final JLabel lblTotalSelisih = new JLabel("Rp 0");

    private final GrafikPerbandinganPanel grafikPanel = new GrafikPerbandinganPanel();
    private final PieChartPanel pieChartPanel = new PieChartPanel();
    private final JRadioButton rbKegiatan = new JRadioButton("Berdasarkan Kegiatan", true);
    private final JRadioButton rbJenisBiaya = new JRadioButton("Berdasarkan Jenis Biaya");

    private final DefaultTableModel modelKegiatan;
    private final DefaultTableModel modelJenisBiaya;

    private List<RekapRow> listKegiatan = Collections.emptyList();
    private List<RekapRow> listJenisBiaya = Collections.emptyList();

    public DashboardPanel() {
        setLayout(new BorderLayout(12, 12));
        setBackground(UiStyle.CANVAS);
        setBorder(BorderFactory.createEmptyBorder(30, 30, 28, 30));

        // 1. Kartu Rekapitulasi Semua Biaya Gabungan
        JPanel cardsPanel = new JPanel(new GridLayout(1, 3, 12, 0));
        cardsPanel.setOpaque(false);
        cardsPanel.add(createSummaryCard("Total Rancangan Anggaran (RAB)", lblTotalRencana, UiStyle.ACCENT));
        cardsPanel.add(createSummaryCard("Total Realisasi Anggaran", lblTotalRealisasi, UiStyle.INK));
        cardsPanel.add(createSummaryCard("Total Selisih", lblTotalSelisih, UiStyle.INK));

        // 2. Panel Grafik Visualisasi
        JPanel chartWrapper = new JPanel(new BorderLayout(6, 10));
        chartWrapper.setBackground(UiStyle.WHITE);
        chartWrapper.setBorder(UiStyle.cardBorder());

        JPanel modePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        modePanel.setBackground(UiStyle.WHITE);
        ButtonGroup bg = new ButtonGroup();
        bg.add(rbKegiatan);
        bg.add(rbJenisBiaya);
        modePanel.add(new JLabel("Tampilan Grafik:"));
        modePanel.add(rbKegiatan);
        modePanel.add(rbJenisBiaya);

        rbKegiatan.addActionListener(e -> updateChart());
        rbJenisBiaya.addActionListener(e -> updateChart());

        JPanel charts = new JPanel(new GridLayout(1, 2, 14, 0));
        charts.setBackground(UiStyle.WHITE);
        grafikPanel.setBorder(UiStyle.cardBorder());
        pieChartPanel.setBorder(UiStyle.cardBorder());
        charts.add(grafikPanel);
        charts.add(pieChartPanel);
        JPanel chartHeading = new JPanel(new BorderLayout(10, 0));
        chartHeading.setOpaque(false);
        chartHeading.add(UiStyle.title("Ringkasan Anggaran", 17), BorderLayout.WEST);
        chartHeading.add(modePanel, BorderLayout.EAST);
        chartWrapper.add(chartHeading, BorderLayout.NORTH);
        chartWrapper.add(charts, BorderLayout.CENTER);

        JPanel topSection = new JPanel(new BorderLayout(10, 16));
        topSection.setOpaque(false);
        topSection.add(cardsPanel, BorderLayout.NORTH);
        topSection.add(chartWrapper, BorderLayout.CENTER);

        JLabel pageTitle = UiStyle.title("Dashboard", 30);
        JPanel pageHeader = new JPanel(new BorderLayout());
        pageHeader.setOpaque(false);
        pageHeader.add(pageTitle, BorderLayout.NORTH);

        // 3. Tabel Rekapitulasi (Berdasarkan Kegiatan & Jenis Biaya)
        modelKegiatan = new DefaultTableModel(
                new String[]{"No", "Nama Kegiatan", "Tanggal", "Total Rencana", "Total Realisasi", "Selisih"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable tblKegiatan = new JTable(modelKegiatan);
        UiStyle.styleTable(tblKegiatan);

        modelJenisBiaya = new DefaultTableModel(
                new String[]{"No", "Kategori / Jenis Biaya", "Total Rencana", "Total Realisasi", "Selisih"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable tblJenisBiaya = new JTable(modelJenisBiaya);
        UiStyle.styleTable(tblJenisBiaya);

        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.addTab("Rekapitulasi Gabungan Berdasarkan Kegiatan", new JScrollPane(tblKegiatan));
        tabbedPane.addTab("Rekapitulasi Gabungan Berdasarkan Jenis Biaya", new JScrollPane(tblJenisBiaya));
        tabbedPane.setBackground(UiStyle.CANVAS);

        JPanel upper = new JPanel(new BorderLayout(0, 15));
        upper.setOpaque(false);
        upper.add(pageHeader, BorderLayout.NORTH);
        upper.add(topSection, BorderLayout.CENTER);
        add(upper, BorderLayout.NORTH);
        add(tabbedPane, BorderLayout.CENTER);
    }

    private JPanel createSummaryCard(String title, JLabel valueLabel, Color accent) {
        return UiStyle.card(title, valueLabel, accent);
    }

    public void refreshData() {
        try {
            BigDecimal[] gabungan = rekapDAO.getRekapSemuaBiayaGabungan();
            lblTotalRencana.setText(FormatUtil.formatRupiah(gabungan[0]));
            lblTotalRealisasi.setText(FormatUtil.formatRupiah(gabungan[1]));
            lblTotalSelisih.setText(FormatUtil.formatRupiah(gabungan[2]));

            listKegiatan = rekapDAO.getRekapBerdasarkanKegiatan();
            modelKegiatan.setRowCount(0);
            int no = 1;
            for (RekapRow row : listKegiatan) {
                modelKegiatan.addRow(new Object[]{
                        no++,
                        row.getLabel(),
                        row.getInfoTambahan(),
                        FormatUtil.formatRupiah(row.getTotalRencana()),
                        FormatUtil.formatRupiah(row.getTotalRealisasi()),
                        FormatUtil.formatRupiah(row.getSelisih())
                });
            }

            listJenisBiaya = rekapDAO.getRekapBerdasarkanJenisBiaya();
            pieChartPanel.setData(listJenisBiaya);
            modelJenisBiaya.setRowCount(0);
            no = 1;
            for (RekapRow row : listJenisBiaya) {
                modelJenisBiaya.addRow(new Object[]{
                        no++,
                        row.getLabel(),
                        FormatUtil.formatRupiah(row.getTotalRencana()),
                        FormatUtil.formatRupiah(row.getTotalRealisasi()),
                        FormatUtil.formatRupiah(row.getSelisih())
                });
            }

            updateChart();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Gagal memuat data dashboard: " + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateChart() {
        if (rbKegiatan.isSelected()) {
            grafikPanel.setData(listKegiatan, "Perbandingan Rencana vs Realisasi Berdasarkan Kegiatan");
        } else {
            grafikPanel.setData(listJenisBiaya, "Perbandingan Rencana vs Realisasi Berdasarkan Jenis Biaya");
        }
    }
}

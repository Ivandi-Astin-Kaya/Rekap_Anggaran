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
    private final JRadioButton rbKegiatan = new JRadioButton("Berdasarkan Kegiatan", true);
    private final JRadioButton rbJenisBiaya = new JRadioButton("Berdasarkan Jenis Biaya");

    private final DefaultTableModel modelKegiatan;
    private final DefaultTableModel modelJenisBiaya;

    private List<RekapRow> listKegiatan = Collections.emptyList();
    private List<RekapRow> listJenisBiaya = Collections.emptyList();

    public DashboardPanel() {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        // 1. Kartu Rekapitulasi Semua Biaya Gabungan
        JPanel cardsPanel = new JPanel(new GridLayout(1, 3, 12, 0));
        cardsPanel.setBorder(BorderFactory.createTitledBorder("Rekapitulasi Semua Biaya Gabungan (Akhir Jabatan)"));
        cardsPanel.add(createSummaryCard("Total Rancangan Anggaran (RAB)", lblTotalRencana, new Color(41, 98, 255)));
        cardsPanel.add(createSummaryCard("Total Realisasi Anggaran", lblTotalRealisasi, new Color(0, 168, 107)));
        cardsPanel.add(createSummaryCard("Total Selisih (Rencana - Realisasi)", lblTotalSelisih, new Color(180, 83, 9)));

        // 2. Panel Grafik Visualisasi
        JPanel chartWrapper = new JPanel(new BorderLayout(6, 6));
        chartWrapper.setBorder(BorderFactory.createTitledBorder("Visualisasi Perbandingan Anggaran"));

        JPanel modePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        ButtonGroup bg = new ButtonGroup();
        bg.add(rbKegiatan);
        bg.add(rbJenisBiaya);
        modePanel.add(new JLabel("Tampilan Grafik:"));
        modePanel.add(rbKegiatan);
        modePanel.add(rbJenisBiaya);

        rbKegiatan.addActionListener(e -> updateChart());
        rbJenisBiaya.addActionListener(e -> updateChart());

        chartWrapper.add(modePanel, BorderLayout.NORTH);
        chartWrapper.add(grafikPanel, BorderLayout.CENTER);

        JPanel topSection = new JPanel(new BorderLayout(10, 10));
        topSection.add(cardsPanel, BorderLayout.NORTH);
        topSection.add(chartWrapper, BorderLayout.CENTER);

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
        tblKegiatan.setRowHeight(24);

        modelJenisBiaya = new DefaultTableModel(
                new String[]{"No", "Kategori / Jenis Biaya", "Total Rencana", "Total Realisasi", "Selisih"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable tblJenisBiaya = new JTable(modelJenisBiaya);
        tblJenisBiaya.setRowHeight(24);

        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.addTab("Rekapitulasi Gabungan Berdasarkan Kegiatan", new JScrollPane(tblKegiatan));
        tabbedPane.addTab("Rekapitulasi Gabungan Berdasarkan Jenis Biaya", new JScrollPane(tblJenisBiaya));

        add(topSection, BorderLayout.NORTH);
        add(tabbedPane, BorderLayout.CENTER);
    }

    private JPanel createSummaryCard(String title, JLabel valueLabel, Color accent) {
        JPanel card = new JPanel(new BorderLayout(4, 6));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(215, 220, 226)),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)
        ));

        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblTitle.setForeground(new Color(90, 95, 105));

        valueLabel.setFont(new Font("SansSerif", Font.BOLD, 18));
        valueLabel.setForeground(accent);

        card.add(lblTitle, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        return card;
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

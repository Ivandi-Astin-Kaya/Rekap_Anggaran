package rekapanggaran.ui;

import rekapanggaran.dao.RealisasiDAO;
import rekapanggaran.dao.RekapDAO;
import rekapanggaran.dao.RencanaDAO;
import rekapanggaran.model.ItemAnggaran;
import rekapanggaran.model.Kegiatan;
import rekapanggaran.model.SelisihItem;
import rekapanggaran.service.AnggaranService;
import rekapanggaran.service.FormatUtil;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class DetailAnggaranPanel extends JPanel {
    private static final String[] KATEGORI_DEFAULT = {
            "Gaji Upah", "Perjalanan", "Barang/Jasa", "Bahan"
    };

    private final RencanaDAO rencanaDAO = new RencanaDAO();
    private final RealisasiDAO realisasiDAO = new RealisasiDAO();
    private final RekapDAO rekapDAO = new RekapDAO();

    private Kegiatan currentKegiatan;
    private final JLabel lblHeaderKegiatan = new JLabel("Kegiatan: -");

    private final AnggaranSubTab tabRencana;
    private final AnggaranSubTab tabRealisasi;
    private final DefaultTableModel modelSelisih;
    private final JLabel lblRingkasanSelisih = new JLabel("Total Rencana: Rp 0 | Total Realisasi: Rp 0 | Selisih: Rp 0");

    public DetailAnggaranPanel(Runnable onBack) {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        // Top Bar
        JPanel topBar = new JPanel(new BorderLayout(10, 0));
        JButton btnKembali = new JButton("<< Kembali ke Daftar Kegiatan");
        btnKembali.addActionListener(e -> onBack.run());

        lblHeaderKegiatan.setFont(new Font("SansSerif", Font.BOLD, 15));
        topBar.add(btnKembali, BorderLayout.WEST);
        topBar.add(lblHeaderKegiatan, BorderLayout.CENTER);

        // Tabs: RAB, Realisasi, Selisih
        tabRencana = new AnggaranSubTab(true);
        tabRealisasi = new AnggaranSubTab(false);

        JPanel tabSelisihPanel = new JPanel(new BorderLayout(8, 8));
        tabSelisihPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        modelSelisih = new DefaultTableModel(
                new String[]{"No", "Kategori Biaya", "Total Rencana (RAB)", "Total Realisasi", "Selisih"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable tblSelisih = new JTable(modelSelisih);
        tblSelisih.setRowHeight(25);
        aturKolomNomor(tblSelisih);

        lblRingkasanSelisih.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblRingkasanSelisih.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));

        tabSelisihPanel.add(new JScrollPane(tblSelisih), BorderLayout.CENTER);
        tabSelisihPanel.add(lblRingkasanSelisih, BorderLayout.SOUTH);

        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.addTab("1. Rancangan Anggaran Biaya (RAB)", tabRencana);
        tabbedPane.addTab("2. Realisasi Anggaran Biaya", tabRealisasi);
        tabbedPane.addTab("3. Selisih Rencana vs Realisasi", tabSelisihPanel);

        tabbedPane.addChangeListener(e -> {
            if (tabbedPane.getSelectedIndex() == 2) {
                loadSelisih();
            }
        });

        add(topBar, BorderLayout.NORTH);
        add(tabbedPane, BorderLayout.CENTER);
    }

    public void setKegiatan(Kegiatan kegiatan) {
        this.currentKegiatan = kegiatan;
        lblHeaderKegiatan.setText("Kegiatan: " + kegiatan.getNamaKegiatan() + " (" + kegiatan.getTanggalKegiatan() + ")");
        tabRencana.onKegiatanChanged();
        tabRealisasi.onKegiatanChanged();
        loadSelisih();
    }

    private void loadSelisih() {
        if (currentKegiatan == null) return;
        try {
            List<SelisihItem> list = rekapDAO.getSelisihPerKegiatan(currentKegiatan.getId());
            modelSelisih.setRowCount(0);
            int no = 1;
            BigDecimal sumRencana = BigDecimal.ZERO;
            BigDecimal sumRealisasi = BigDecimal.ZERO;

            for (SelisihItem item : list) {
                sumRencana = sumRencana.add(item.getTotalRencana());
                sumRealisasi = sumRealisasi.add(item.getTotalRealisasi());
                modelSelisih.addRow(new Object[]{
                        no++,
                        item.getKategoriBiaya(),
                        FormatUtil.formatRupiah(item.getTotalRencana()),
                        FormatUtil.formatRupiah(item.getTotalRealisasi()),
                        FormatUtil.formatRupiah(item.getSelisih())
                });
            }

            BigDecimal totalSelisih = sumRencana.subtract(sumRealisasi);
            lblRingkasanSelisih.setText(
                    "Total Rencana: " + FormatUtil.formatRupiah(sumRencana) +
                            "   |   Total Realisasi: " + FormatUtil.formatRupiah(sumRealisasi) +
                            "   |   Selisih Akhir Kegiatan: " + FormatUtil.formatRupiah(totalSelisih)
            );
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Gagal menghitung selisih: " + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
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
        private final JComboBox<String> cmbKategori = new JComboBox<>(KATEGORI_DEFAULT);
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

        public AnggaranSubTab(boolean isRencana) {
            this.isRencana = isRencana;
            setLayout(new BorderLayout(10, 10));
            setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

            txtJumlahAuto.setEditable(false);
            txtJumlahAuto.setFocusable(false);
            txtJumlahAuto.setFont(txtJumlahAuto.getFont().deriveFont(Font.BOLD));
            cmbKategori.setEditable(false);

            // Form Panel: 2 baris x 3 kolom (Kiri, Tengah, Kanan)
            JPanel formPanel = new JPanel(new GridBagLayout());
            formPanel.setBorder(BorderFactory.createTitledBorder(
                    isRencana ? "Form Item Rancangan Anggaran Biaya (RAB)" : "Form Item Realisasi Anggaran Biaya"
            ));
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(5, 6, 5, 6);
            gbc.fill = GridBagConstraints.HORIZONTAL;

            // Baris 0: Keterangan (kiri) | Kategori Biaya (tengah) | Unit (kanan)
            gbc.gridy = 0;

            gbc.gridx = 0; gbc.weightx = 0;
            formPanel.add(new JLabel("Keterangan:"), gbc);
            gbc.gridx = 1; gbc.weightx = 1.0;
            formPanel.add(txtKeterangan, gbc);

            gbc.gridx = 2; gbc.weightx = 0;
            formPanel.add(new JLabel("Kategori Biaya:"), gbc);
            gbc.gridx = 3; gbc.weightx = 1.0;
            formPanel.add(cmbKategori, gbc);

            gbc.gridx = 4; gbc.weightx = 0;
            formPanel.add(new JLabel("Unit:"), gbc);
            gbc.gridx = 5; gbc.weightx = 1.0;
            formPanel.add(txtUnit, gbc);

            // Baris 1: Volume (kiri) | Harga Satuan (tengah) | Jumlah (kanan & read-only)
            gbc.gridy = 1;

            gbc.gridx = 0; gbc.weightx = 0;
            formPanel.add(new JLabel("Volume:"), gbc);
            gbc.gridx = 1; gbc.weightx = 1.0;
            formPanel.add(txtVolume, gbc);

            gbc.gridx = 2; gbc.weightx = 0;
            formPanel.add(new JLabel("Harga Satuan:"), gbc);
            gbc.gridx = 3; gbc.weightx = 1.0;
            formPanel.add(txtHargaSatuan, gbc);

            gbc.gridx = 4; gbc.weightx = 0;
            formPanel.add(new JLabel("Jumlah:"), gbc);
            gbc.gridx = 5; gbc.weightx = 1.0;
            formPanel.add(txtJumlahAuto, gbc);

            // Baris 2: Tombol Aksi
            JPanel btnBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
            JButton btnTambah = new JButton("+ Tambah");
            JButton btnUbah = new JButton("Simpan Perubahan");
            JButton btnHapus = new JButton("Hapus");
            JButton btnReset = new JButton("Bersihkan Form");
            btnBar.add(btnTambah);
            btnBar.add(btnUbah);
            btnBar.add(btnHapus);
            btnBar.add(btnReset);

            gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 6; gbc.weightx = 1.0;
            formPanel.add(btnBar, gbc);

            // Filter & Tabel
            JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
            cmbFilterKategori.addItem("Semua");
            for (String kat : KATEGORI_DEFAULT) {
                cmbFilterKategori.addItem(kat);
            }
            filterBar.add(new JLabel("Cari Item:"));
            filterBar.add(txtCari);
            filterBar.add(new JLabel("Filter Kategori:"));
            filterBar.add(cmbFilterKategori);

            tableModel = new DefaultTableModel(
                    new String[]{"No", "Keterangan", "Kategori Biaya", "Volume", "Unit", "Harga Satuan", "Jumlah"}, 0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };
            table = new JTable(tableModel);
            table.setRowHeight(24);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            aturKolomNomor(table);

            JPanel centerArea = new JPanel(new BorderLayout(6, 6));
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
                    tableModel.addRow(new Object[]{
                            no++,
                            item.getKeterangan(),
                            item.getKategoriBiaya(),
                            FormatUtil.formatAngka(item.getVolume()),
                            item.getUnit(),
                            FormatUtil.formatRupiah(item.getHargaSatuan()),
                            FormatUtil.formatRupiah(item.getJumlah())
                    });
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
                    realisasiDAO.insert(item);
                }
                resetForm();
                loadItems();
                loadSelisih();
                JOptionPane.showMessageDialog(this, "Item anggaran berhasil ditambahkan.");
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Validasi Input", JOptionPane.WARNING_MESSAGE);
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Gagal menyimpan item: " + ex.getMessage(), "Error Database", JOptionPane.ERROR_MESSAGE);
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
                    realisasiDAO.update(item);
                }
                resetForm();
                loadItems();
                loadSelisih();
                JOptionPane.showMessageDialog(this, "Item anggaran berhasil diperbarui.");
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Validasi Input", JOptionPane.WARNING_MESSAGE);
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Gagal mengubah item: " + ex.getMessage(), "Error Database", JOptionPane.ERROR_MESSAGE);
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
                    JOptionPane.showMessageDialog(this, "Item anggaran berhasil dihapus.");
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(this, "Gagal menghapus item: " + ex.getMessage(), "Error Database", JOptionPane.ERROR_MESSAGE);
                }
            }
        }

        private void resetForm() {
            selectedItemId = null;
            txtKeterangan.setText("");
            cmbKategori.setSelectedIndex(0);
            txtUnit.setText("");
            txtVolume.setText("");
            txtHargaSatuan.setText("");
            txtJumlahAuto.setText("Rp 0");
            table.clearSelection();
            txtKeterangan.requestFocusInWindow();
        }
    }
}
package rekapanggaran.ui;

import rekapanggaran.dao.KegiatanDAO;
import rekapanggaran.model.Kegiatan;
import rekapanggaran.service.AnggaranService;
import rekapanggaran.service.FormatUtil;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class KegiatanPanel extends JPanel {
    private final KegiatanDAO kegiatanDAO = new KegiatanDAO();
    private final Consumer<Kegiatan> onOpenDetail;

    private final JTextField txtNama = new JTextField(22);
    private final JTextField txtTanggal = new JTextField(LocalDate.now().toString(), 12);
    private final JTextField txtKeterangan = new JTextField(28);
    private final JTextField txtCari = new JTextField(22);

    private final DefaultTableModel tableModel;
    private final JTable table;
    private List<Kegiatan> currentList = new ArrayList<>();
    private Integer selectedId = null;
    private Runnable onDataChanged = () -> { };

    public KegiatanPanel(Consumer<Kegiatan> onOpenDetail) {
        this.onOpenDetail = onOpenDetail;
        setLayout(new BorderLayout(12, 12));
        setBackground(UiStyle.CANVAS);
        setBorder(BorderFactory.createEmptyBorder(12, 14, 14, 14));

        // Form Input Kegiatan
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBackground(UiStyle.WHITE);
        formPanel.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0;
        formPanel.add(new JLabel("Nama Kegiatan:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1.0;
        formPanel.add(txtNama, gbc);

        gbc.gridx = 2; gbc.weightx = 0;
        formPanel.add(new JLabel("Tanggal (YYYY-MM-DD):"), gbc);
        gbc.gridx = 3; gbc.weightx = 0.5;
        formPanel.add(txtTanggal, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0;
        formPanel.add(new JLabel("Keterangan:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 3; gbc.weightx = 1.0;
        formPanel.add(txtKeterangan, gbc);

        JPanel btnPanel = new JPanel(new BorderLayout());
        JPanel actionButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        actionButtons.setOpaque(false);
        JButton btnTambah = new JButton("+ Tambah Kegiatan");
        JButton btnUbah = new JButton("Simpan Perubahan");
        JButton btnHapus = new JButton("Hapus");
        JButton btnReset = new JButton("Bersihkan Form");
        JButton btnBukaDetail = new JButton("Kelola RAB & Realisasi >>");
        btnBukaDetail.setFont(btnBukaDetail.getFont().deriveFont(Font.BOLD));
        UiStyle.styleButton(btnTambah, false);
        UiStyle.styleButton(btnUbah, false);
        UiStyle.styleButton(btnHapus, false);
        UiStyle.styleButton(btnReset, false);
        UiStyle.styleButton(btnBukaDetail, false);

        actionButtons.add(btnTambah);
        actionButtons.add(btnUbah);
        actionButtons.add(btnHapus);
        actionButtons.add(btnReset);
        btnPanel.add(actionButtons, BorderLayout.WEST);
        btnPanel.add(btnBukaDetail, BorderLayout.EAST);

        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 4;
        formPanel.add(btnPanel, gbc);

        // Panel Pencarian + Tabel
        JPanel centerPanel = new JPanel(new BorderLayout(8, 12));
        centerPanel.setBackground(UiStyle.CANVAS);
        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        searchPanel.setOpaque(false);
        searchPanel.add(new JLabel("Cari Kegiatan:"));
        searchPanel.add(txtCari);
        searchPanel.add(new JLabel("(Klik 2x baris untuk membuka RAB & Realisasi)"));

        tableModel = new DefaultTableModel(
                new String[]{"No", "Nama Kegiatan", "Tanggal", "Total RAB", "Total Realisasi", "Selisih", "Keterangan"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        UiStyle.styleTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        centerPanel.add(searchPanel, BorderLayout.NORTH);
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(null);
        JPanel tableCard = new JPanel(new BorderLayout());
        tableCard.setBackground(UiStyle.WHITE);
        tableCard.setBorder(UiStyle.cardBorder());
        tableCard.add(tableScroll, BorderLayout.CENTER);
        centerPanel.add(tableCard, BorderLayout.CENTER);

        JLabel pageTitle = UiStyle.title("Kegiatan", 26);
        JPanel pageHeader = new JPanel(new BorderLayout());
        pageHeader.setOpaque(false);
        pageHeader.add(pageTitle, BorderLayout.WEST);
        JPanel formWrapper = new JPanel(new BorderLayout());
        formWrapper.setBackground(UiStyle.WHITE);
        formWrapper.setBorder(UiStyle.cardBorder());
        formWrapper.add(formPanel, BorderLayout.CENTER);
        JPanel north = new JPanel(new BorderLayout(0, 12));
        north.setOpaque(false);
        north.add(pageHeader, BorderLayout.NORTH);
        north.add(formWrapper, BorderLayout.CENTER);
        add(north, BorderLayout.NORTH);
        add(centerPanel, BorderLayout.CENTER);

        // Listeners
        btnTambah.addActionListener(e -> tambahKegiatan());
        btnUbah.addActionListener(e -> ubahKegiatan());
        btnHapus.addActionListener(e -> hapusKegiatan());
        btnReset.addActionListener(e -> resetForm());
        btnBukaDetail.addActionListener(e -> bukaDetailTerpilih());

        txtCari.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { loadData(); }
            @Override public void removeUpdate(DocumentEvent e) { loadData(); }
            @Override public void changedUpdate(DocumentEvent e) { loadData(); }
        });

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                pilihBaris();
            }
        });

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    bukaDetailTerpilih();
                }
            }
        });
    }

    public void setOnDataChanged(Runnable onDataChanged) {
        this.onDataChanged = onDataChanged != null ? onDataChanged : () -> { };
    }

    public void prepareNewActivity() {
        resetForm();
        txtNama.requestFocusInWindow();
    }

    public void loadData() {
        try {
            currentList = kegiatanDAO.findAll(txtCari.getText());
            tableModel.setRowCount(0);
            int no = 1;
            for (Kegiatan k : currentList) {
                tableModel.addRow(new Object[]{
                        no++,
                        k.getNamaKegiatan(),
                        k.getTanggalKegiatan().toString(),
                        FormatUtil.formatRupiah(k.getTotalRencana()),
                        FormatUtil.formatRupiah(k.getTotalRealisasi()),
                        FormatUtil.formatRupiah(k.getSelisih()),
                        k.getKeterangan()
                });
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Gagal memuat data kegiatan: " + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void pilihBaris() {
        int row = table.getSelectedRow();
        if (row >= 0 && row < currentList.size()) {
            Kegiatan k = currentList.get(row);
            selectedId = k.getId();
            txtNama.setText(k.getNamaKegiatan());
            txtTanggal.setText(k.getTanggalKegiatan().toString());
            txtKeterangan.setText(k.getKeterangan() != null ? k.getKeterangan() : "");
        }
    }

    private void tambahKegiatan() {
        try {
            Kegiatan k = AnggaranService.validasiKegiatan(
                    txtNama.getText(), txtTanggal.getText(), txtKeterangan.getText()
            );
            kegiatanDAO.insert(k);
            resetForm();
            loadData();
            onDataChanged.run();
            JOptionPane.showMessageDialog(this, "Kegiatan berhasil ditambahkan.");
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validasi Input", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Gagal menyimpan kegiatan: " + ex.getMessage(), "Error Database", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void ubahKegiatan() {
        if (selectedId == null) {
            JOptionPane.showMessageDialog(this, "Pilih kegiatan dari tabel terlebih dahulu untuk diubah.",
                    "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            Kegiatan k = AnggaranService.validasiKegiatan(
                    txtNama.getText(), txtTanggal.getText(), txtKeterangan.getText()
            );
            k.setId(selectedId);
            kegiatanDAO.update(k);
            resetForm();
            loadData();
            onDataChanged.run();
            JOptionPane.showMessageDialog(this, "Data kegiatan berhasil diperbarui.");
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validasi Input", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Gagal mengubah kegiatan: " + ex.getMessage(), "Error Database", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void hapusKegiatan() {
        if (selectedId == null) {
            JOptionPane.showMessageDialog(this, "Pilih kegiatan dari tabel terlebih dahulu untuk dihapus.",
                    "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Yakin ingin menghapus kegiatan ini?\nSeluruh item RAB dan Realisasi di dalamnya juga akan ikut terhapus.",
                "Konfirmasi Hapus Kegiatan",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm == JOptionPane.YES_OPTION) {
            try {
                kegiatanDAO.delete(selectedId);
                resetForm();
                loadData();
                onDataChanged.run();
                JOptionPane.showMessageDialog(this, "Kegiatan berhasil dihapus.");
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Gagal menghapus kegiatan: " + ex.getMessage(),
                        "Error Database", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void bukaDetailTerpilih() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= currentList.size()) {
            JOptionPane.showMessageDialog(this, "Pilih salah satu kegiatan pada tabel terlebih dahulu.",
                    "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        onOpenDetail.accept(currentList.get(row));
    }

    private void resetForm() {
        selectedId = null;
        txtNama.setText("");
        txtTanggal.setText(LocalDate.now().toString());
        txtKeterangan.setText("");
        table.clearSelection();
    }
}

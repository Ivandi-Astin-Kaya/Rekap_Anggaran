package rekapanggaran.ui;

import rekapanggaran.dao.PeriodeDAO;
import rekapanggaran.model.Periode;
import rekapanggaran.service.PeriodeService;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class PeriodePanel extends JPanel {
    private final PeriodeDAO periodeDAO = new PeriodeDAO();
    private final Consumer<Integer> onDataChanged;
    private final JTextField txtKode = new JTextField(16);
    private final JTextField txtNama = new JTextField(24);
    private final JTextField txtTanggalMulai = new JTextField(12);
    private final JTextField txtTanggalSelesai = new JTextField(12);
    private final JRadioButton radioAktif = new JRadioButton("Aktif", true);
    private final JRadioButton radioNonaktif = new JRadioButton("Nonaktif");
    private final JTextField txtKeterangan = new JTextField(30);
    private final JTextField txtCari = new JTextField(20);
    private final DefaultTableModel tableModel;
    private final JTable table;
    private List<Periode> currentList = new ArrayList<>();
    private Integer selectedId;

    public PeriodePanel(Consumer<Integer> onDataChanged) {
        this.onDataChanged = onDataChanged != null ? onDataChanged : id -> { };
        setLayout(new BorderLayout(12, 12));
        setBackground(UiStyle.CANVAS);
        setBorder(BorderFactory.createEmptyBorder(12, 14, 14, 14));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UiStyle.WHITE);
        form.setBorder(BorderFactory.createEmptyBorder(14, 16, 12, 16));
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.anchor = GridBagConstraints.WEST;

        addField(form, constraints, 0, 0, "Kode Periode:", txtKode);
        addField(form, constraints, 2, 0, "Nama Periode:", txtNama);
        addField(form, constraints, 0, 1, "Tanggal Mulai (YYYY-MM-DD):", txtTanggalMulai);
        addField(form, constraints, 2, 1, "Tanggal Selesai (YYYY-MM-DD):", txtTanggalSelesai);

        Font labelFont = new JLabel().getFont();
        radioAktif.setFont(labelFont);
        radioNonaktif.setFont(labelFont);
        radioAktif.setOpaque(false);
        radioNonaktif.setOpaque(false);
        radioAktif.setFocusPainted(false);
        radioNonaktif.setFocusPainted(false);

        ButtonGroup statusGroup = new ButtonGroup();
        statusGroup.add(radioAktif);
        statusGroup.add(radioNonaktif);

        JPanel statusOptions = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        statusOptions.setOpaque(false);
        statusOptions.add(radioAktif);
        statusOptions.add(radioNonaktif);

        constraints.gridy = 2;
        constraints.gridx = 0;
        constraints.gridwidth = 1;
        constraints.weightx = 0;
        constraints.insets = new Insets(8, 4, 6, 8);
        form.add(new JLabel("Status:"), constraints);

        constraints.gridx = 1;
        constraints.weightx = 1;
        constraints.insets = new Insets(8, 4, 6, 20);
        form.add(statusOptions, constraints);

        constraints.gridx = 2;
        constraints.weightx = 0;
        constraints.insets = new Insets(8, 4, 6, 8);
        form.add(new JLabel("Keterangan:"), constraints);

        constraints.gridx = 3;
        constraints.gridwidth = 1;
        constraints.weightx = 1;
        constraints.insets = new Insets(8, 4, 6, 4);
        form.add(txtKeterangan, constraints);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        actions.setOpaque(false);
        JButton btnTambah = new JButton("+ Tambah Periode");
        JButton btnUbah = new JButton("Simpan Perubahan");
        JButton btnHapus = new JButton("Hapus");
        JButton btnReset = new JButton("Bersihkan Form");
        for (JButton button : List.of(btnTambah, btnUbah, btnHapus, btnReset)) {
            UiStyle.styleButton(button, false);
            actions.add(button);
        }
        constraints.gridx = 0;
        constraints.gridy = 3;
        constraints.gridwidth = 4;
        constraints.weightx = 1;
        constraints.insets = new Insets(10, 4, 2, 4);
        form.add(actions, constraints);

        tableModel = new DefaultTableModel(new String[]{
                "ID", "Kode", "Nama Periode", "Tanggal Mulai", "Tanggal Selesai", "Status", "Keterangan"
        }, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        UiStyle.styleTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setMaxWidth(60);
        table.getColumnModel().getColumn(1).setPreferredWidth(110);
        table.getColumnModel().getColumn(2).setPreferredWidth(180);
        table.getColumnModel().getColumn(3).setPreferredWidth(130);
        table.getColumnModel().getColumn(4).setPreferredWidth(130);
        table.getColumnModel().getColumn(5).setPreferredWidth(80);
        table.getColumnModel().getColumn(6).setPreferredWidth(240);

        JPanel search = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        search.setOpaque(false);
        search.add(new JLabel("Cari Periode:"));
        search.add(txtCari);
        JPanel tableCard = new JPanel(new BorderLayout(0, 8));
        tableCard.setBackground(UiStyle.WHITE);
        tableCard.setBorder(UiStyle.cardBorder());
        tableCard.add(search, BorderLayout.NORTH);
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(null);
        tableCard.add(tableScroll, BorderLayout.CENTER);

        JLabel title = UiStyle.title("Periode Organisasi", 26);
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(title, BorderLayout.WEST);
        JPanel formWrapper = new JPanel(new BorderLayout());
        formWrapper.setBackground(UiStyle.WHITE);
        formWrapper.setBorder(UiStyle.cardBorder());
        formWrapper.add(form, BorderLayout.CENTER);
        JPanel north = new JPanel(new BorderLayout(0, 12));
        north.setOpaque(false);
        north.add(header, BorderLayout.NORTH);
        north.add(formWrapper, BorderLayout.CENTER);

        add(north, BorderLayout.NORTH);
        add(tableCard, BorderLayout.CENTER);

        btnTambah.addActionListener(e -> tambahPeriode());
        btnUbah.addActionListener(e -> ubahPeriode());
        btnHapus.addActionListener(e -> hapusPeriode());
        btnReset.addActionListener(e -> resetForm());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) pilihBaris();
        });
        txtCari.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { loadData(); }
            @Override public void removeUpdate(DocumentEvent e) { loadData(); }
            @Override public void changedUpdate(DocumentEvent e) { loadData(); }
        });
        loadData();
    }

    private void addField(JPanel panel, GridBagConstraints constraints, int column, int row,
                          String label, JComponent field) {
        int topInset = row == 0 ? 4 : 8;
        int rightInsetAfterField = column == 0 ? 20 : 4;

        constraints.gridy = row;
        constraints.gridx = column;
        constraints.gridwidth = 1;
        constraints.weightx = 0;
        constraints.insets = new Insets(topInset, 4, 4, 8);
        panel.add(new JLabel(label), constraints);

        constraints.gridx = column + 1;
        constraints.weightx = 1;
        constraints.insets = new Insets(topInset, 4, 4, rightInsetAfterField);
        panel.add(field, constraints);
    }

    public void loadData() {
        try {
            Integer idTerpilih = selectedId;
            currentList = periodeDAO.findAll(txtCari.getText());
            tableModel.setRowCount(0);
            for (Periode periode : currentList) {
                tableModel.addRow(new Object[]{
                        periode.getId(), periode.getKodePeriode(), periode.getNamaPeriode(),
                        periode.getTanggalMulai(), periode.getTanggalSelesai(),
                        periode.isStatusAktif() ? "Aktif" : "Nonaktif", periode.getKeterangan()
                });
            }
            if (idTerpilih != null) {
                for (int i = 0; i < currentList.size(); i++) {
                    if (currentList.get(i).getId() == idTerpilih) {
                        table.setRowSelectionInterval(i, i);
                        return;
                    }
                }
            }
            selectedId = null;
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Gagal memuat data periode: " + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void pilihBaris() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        int modelRow = table.convertRowIndexToModel(row);
        if (modelRow < 0 || modelRow >= currentList.size()) return;
        Periode periode = currentList.get(modelRow);
        selectedId = periode.getId();
        txtKode.setText(periode.getKodePeriode());
        txtNama.setText(periode.getNamaPeriode());
        txtTanggalMulai.setText(periode.getTanggalMulai().toString());
        txtTanggalSelesai.setText(periode.getTanggalSelesai().toString());
        radioAktif.setSelected(periode.isStatusAktif());
        radioNonaktif.setSelected(!periode.isStatusAktif());
        txtKeterangan.setText(periode.getKeterangan() == null ? "" : periode.getKeterangan());
    }

    private Periode bacaForm() {
        return PeriodeService.validasiPeriode(txtKode.getText(), txtNama.getText(),
                txtTanggalMulai.getText(), txtTanggalSelesai.getText(), radioAktif.isSelected(),
                txtKeterangan.getText());
    }

    private void tambahPeriode() {
        try {
            Periode periode = bacaForm();
            int id = periodeDAO.insert(periode);
            selectedId = id;
            loadData();
            onDataChanged.accept(id);
            JOptionPane.showMessageDialog(this, "Periode berhasil ditambahkan.",
                    "Berhasil", JOptionPane.INFORMATION_MESSAGE);
        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Validasi Periode", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Gagal menambahkan periode: " + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void ubahPeriode() {
        if (selectedId == null) {
            JOptionPane.showMessageDialog(this, "Pilih periode yang akan diubah.",
                    "Periode Belum Dipilih", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            Periode periode = bacaForm();
            periode.setId(selectedId);
            if (!periodeDAO.update(periode)) {
                JOptionPane.showMessageDialog(this, "Periode tidak ditemukan atau sudah dihapus.",
                        "Periode Tidak Ditemukan", JOptionPane.WARNING_MESSAGE);
                return;
            }
            loadData();
            onDataChanged.accept(selectedId);
            JOptionPane.showMessageDialog(this, "Periode berhasil diperbarui.",
                    "Berhasil", JOptionPane.INFORMATION_MESSAGE);
        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Validasi Periode", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Gagal memperbarui periode: " + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void hapusPeriode() {
        if (selectedId == null) {
            JOptionPane.showMessageDialog(this, "Pilih periode yang akan dihapus.",
                    "Periode Belum Dipilih", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int konfirmasi = JOptionPane.showConfirmDialog(this,
                "Hapus periode yang dipilih? Periode yang masih dipakai kegiatan tidak dapat dihapus.",
                "Konfirmasi Hapus", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (konfirmasi != JOptionPane.YES_OPTION) return;

        try {
            if (periodeDAO.delete(selectedId)) {
                selectedId = null;
                resetForm();
                loadData();
                onDataChanged.accept(null);
                JOptionPane.showMessageDialog(this, "Periode berhasil dihapus.",
                        "Berhasil", JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (SQLException e) {
            if (e.getErrorCode() == 1451 || "23000".equals(e.getSQLState())) {
                JOptionPane.showMessageDialog(this,
                        "Periode tidak dapat dihapus karena masih digunakan oleh kegiatan.",
                        "Periode Masih Digunakan", JOptionPane.WARNING_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, "Gagal menghapus periode: " + e.getMessage(),
                        "Error Database", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void resetForm() {
        selectedId = null;
        table.clearSelection();
        txtKode.setText("");
        txtNama.setText("");
        txtTanggalMulai.setText("");
        txtTanggalSelesai.setText("");
        radioAktif.setSelected(true);
        txtKeterangan.setText("");
    }
}
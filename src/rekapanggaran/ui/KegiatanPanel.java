package rekapanggaran.ui;

import rekapanggaran.dao.KegiatanDAO;
import rekapanggaran.model.Kegiatan;
import rekapanggaran.model.Periode;
import rekapanggaran.service.AnggaranService;
import rekapanggaran.service.FormatUtil;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

public class KegiatanPanel extends JPanel {
    private final KegiatanDAO kegiatanDAO = new KegiatanDAO();
    private final Consumer<Kegiatan> onOpenDetail;

    private final JTextField txtNama = new JTextField(22);
    private final JTextField txtTanggal = new JTextField(LocalDate.now().toString(), 12);
    private final JTextField txtKeterangan = new JTextField(28);
    private final JTextField txtCari = new JTextField(22);
    private final JTextField txtPeriode = new JTextField(22);

    private final DefaultTableModel tableModel;
    private final JTable table;
    private List<Kegiatan> currentList = new ArrayList<>();
    private Integer selectedId = null;
    private Integer periodeId;
    private Periode selectedPeriode;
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

        gbc.gridx = 2; gbc.gridy = 0; gbc.weightx = 0;
        formPanel.add(new JLabel("Tanggal (YYYY-MM-DD):"), gbc);
        gbc.gridx = 3; gbc.weightx = 0; gbc.gridwidth = 1;
        JPanel datePanel = new JPanel(new BorderLayout(6, 0));
        datePanel.setOpaque(false);
        datePanel.add(txtTanggal, BorderLayout.CENTER);
        JButton btnPilihTanggal = new JButton("Kalender");
        UiStyle.styleButton(btnPilihTanggal, false);
        btnPilihTanggal.addActionListener(e ->
                new CalendarDialog(SwingUtilities.getWindowAncestor(this), txtTanggal).setVisible(true));
        datePanel.add(btnPilihTanggal, BorderLayout.EAST);
        formPanel.add(datePanel, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0; gbc.gridwidth = 1;
        formPanel.add(new JLabel("Periode:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.6;
        txtPeriode.setEditable(false);
        txtPeriode.setPreferredSize(new Dimension(220, txtPeriode.getPreferredSize().height));
        formPanel.add(txtPeriode, gbc);
        gbc.gridx = 2; gbc.weightx = 0; gbc.gridwidth = 1;
        formPanel.add(new JLabel("Keterangan:"), gbc);
        gbc.gridx = 3; gbc.gridwidth = 1; gbc.weightx = 1.0;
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
        table.setShowGrid(true);
        table.setShowVerticalLines(true);
        table.setShowHorizontalLines(true);
        table.setGridColor(new Color(210, 216, 225));
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        var kolomNomor = table.getColumnModel().getColumn(0);
        kolomNomor.setMinWidth(35);
        kolomNomor.setPreferredWidth(40);
        kolomNomor.setMaxWidth(45);
        kolomNomor.setResizable(false);
        DefaultTableCellRenderer perataanNomor = new DefaultTableCellRenderer();
        perataanNomor.setHorizontalAlignment(SwingConstants.CENTER);
        kolomNomor.setCellRenderer(perataanNomor);
        TableCellRenderer headerDefault = table.getTableHeader().getDefaultRenderer();
        kolomNomor.setHeaderRenderer((headerTable, value, selected, focused, row, column) -> {
            Component header = headerDefault.getTableCellRendererComponent(
                    headerTable, value, selected, focused, row, column);
            if (header instanceof JLabel label) {
                label.setHorizontalAlignment(SwingConstants.CENTER);
            }
            return header;
        });
        table.getColumnModel().getColumn(1).setPreferredWidth(180);
        table.getColumnModel().getColumn(2).setPreferredWidth(120);
        table.getColumnModel().getColumn(3).setPreferredWidth(130);
        table.getColumnModel().getColumn(4).setPreferredWidth(150);
        table.getColumnModel().getColumn(5).setPreferredWidth(130);
        table.getColumnModel().getColumn(6).setPreferredWidth(260);
        updateNamaKegiatanColumnWidth();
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
        txtNama.addActionListener(e -> txtKeterangan.requestFocusInWindow());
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
        loadData();
    }

    public void setOnDataChanged(Runnable onDataChanged) {
        this.onDataChanged = onDataChanged != null ? onDataChanged : () -> { };
    }

    public void prepareNewActivity() {
        resetForm();
        txtNama.requestFocusInWindow();
    }

    public void setPeriode(Periode periode) {
        Integer periodeId = periode == null ? null : periode.getId();
        boolean berubah = !Objects.equals(this.periodeId, periodeId);
        this.selectedPeriode = periode;
        this.periodeId = periodeId;
        txtPeriode.setText(formatPeriode(periode));
        if (berubah) {
            selectedId = null;
            bersihkanFieldForm();
        }
        if (berubah) loadData();
    }

    public void loadData() {
        try {
            Integer idTerpilih = selectedId;
            table.clearSelection();
            currentList = kegiatanDAO.findAll(txtCari.getText(), periodeId);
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
            updateNamaKegiatanColumnWidth();
            boolean kegiatanTerpilihDitemukan = idTerpilih == null;
            if (idTerpilih != null) {
                for (int i = 0; i < currentList.size(); i++) {
                    if (currentList.get(i).getId() == idTerpilih) {
                        table.setRowSelectionInterval(i, i);
                        kegiatanTerpilihDitemukan = true;
                        break;
                    }
                }
            }
            if (!kegiatanTerpilihDitemukan) resetForm();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Gagal memuat data kegiatan: " + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateNamaKegiatanColumnWidth() {
        TableColumn kolomNama = table.getColumnModel().getColumn(1);
        FontMetrics metrics = table.getFontMetrics(table.getFont());
        int lebar = metrics.stringWidth("Nama Kegiatan");
        for (Kegiatan kegiatan : currentList) {
            String nama = kegiatan.getNamaKegiatan();
            if (nama != null) {
                lebar = Math.max(lebar, metrics.stringWidth(nama));
            }
        }
        lebar += table.getIntercellSpacing().width + 20;
        kolomNama.setPreferredWidth(lebar);
    }

    private void pilihBaris() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow < 0) {
            selectedId = null;
            return;
        }

        int modelRow = table.convertRowIndexToModel(selectedRow);
        if (modelRow < 0 || modelRow >= currentList.size()) {
            selectedId = null;
            return;
        }

        Kegiatan k = currentList.get(modelRow);
        selectedId = k.getId();
        txtNama.setText(k.getNamaKegiatan());
        txtTanggal.setText(k.getTanggalKegiatan().toString());
        txtKeterangan.setText(k.getKeterangan() != null ? k.getKeterangan() : "");
    }

    private void tambahKegiatan() {
        try {
            Kegiatan k = AnggaranService.validasiKegiatan(
                    txtNama.getText(), txtTanggal.getText(), txtKeterangan.getText()
            );
            Periode periodeTerpilih = getPeriodeTerpilih();
            k.setPeriodeId(periodeTerpilih.getId());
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
            Periode periodeTerpilih = getPeriodeTerpilih();
            k.setPeriodeId(periodeTerpilih.getId());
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
        int kegiatanId = selectedId;
        KegiatanDAO.JumlahItemTerkait jumlah;
        try {
            jumlah = kegiatanDAO.hitungItemTerkait(kegiatanId);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Gagal memeriksa item anggaran kegiatan: " + ex.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (jumlah.rencana() > 0 || jumlah.realisasi() > 0) {
            JOptionPane.showMessageDialog(this,
                    "Kegiatan tidak dapat dihapus karena masih memiliki item anggaran.\n" +
                            "Jumlah item RAB: " + jumlah.rencana() + "\n" +
                            "Jumlah item realisasi: " + jumlah.realisasi() + "\n" +
                            "Hapus item terkait terlebih dahulu jika memang ingin menghapus kegiatan.",
                    "Kegiatan Masih Memiliki Anggaran", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Jumlah item RAB: 0\nJumlah item realisasi: 0\n" +
                        "Hanya kegiatan ini yang akan dihapus. Lanjutkan?",
                "Konfirmasi Hapus Kegiatan",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) return;

        try {
            kegiatanDAO.delete(kegiatanId);
            resetForm();
            loadData();
            onDataChanged.run();
            JOptionPane.showMessageDialog(this, "Kegiatan berhasil dihapus.");
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 1451 || "23000".equals(ex.getSQLState())) {
                JOptionPane.showMessageDialog(this,
                        "Kegiatan tidak dapat dihapus karena masih memiliki data anggaran. " +
                                "Periksa kembali item RAB dan realisasi yang terkait.",
                        "Kegiatan Masih Memiliki Anggaran", JOptionPane.WARNING_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, "Gagal menghapus kegiatan: " + ex.getMessage(),
                        "Error Database", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void bukaDetailTerpilih() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Pilih salah satu kegiatan pada tabel terlebih dahulu.",
                    "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int modelRow = table.convertRowIndexToModel(selectedRow);
        if (modelRow < 0 || modelRow >= currentList.size()) {
            return;
        }
        onOpenDetail.accept(currentList.get(modelRow));
    }

    private void resetForm() {
        selectedId = null;
        bersihkanFieldForm();
    }

    private void bersihkanFieldForm() {
        txtNama.setText("");
        txtTanggal.setText(LocalDate.now().toString());
        txtKeterangan.setText("");
        table.clearSelection();
    }

    private Periode getPeriodeTerpilih() {
        if (selectedPeriode == null) {
            throw new IllegalArgumentException("Pilih periode tampilan pada bagian atas sebelum menyimpan kegiatan.");
        }
        return selectedPeriode;
    }

    private String formatPeriode(Periode periode) {
        if (periode == null) return "Tidak ada periode tersedia";
        return periode.getNamaPeriode() + " (" + periode.getKodePeriode() + ")"
                + (periode.isStatusAktif() ? "" : " — Nonaktif");
    }

    private static class CalendarDialog extends JDialog {
        private final JTextField targetField;
        private final JLabel monthLabel = new JLabel("", SwingConstants.CENTER);
        private final JPanel datesPanel = new JPanel(new GridLayout(6, 7, 4, 4));
        private YearMonth displayedMonth;

        private CalendarDialog(Window owner, JTextField targetField) {
            super(owner, "Pilih Tanggal", Dialog.ModalityType.APPLICATION_MODAL);
            this.targetField = targetField;
            LocalDate selectedDate;
            try {
                selectedDate = LocalDate.parse(targetField.getText().trim());
            } catch (DateTimeParseException ex) {
                selectedDate = LocalDate.now();
            }
            displayedMonth = YearMonth.from(selectedDate);

            JPanel header = new JPanel(new BorderLayout(8, 0));
            JButton previousMonth = new JButton("<");
            JButton nextMonth = new JButton(">");
            previousMonth.addActionListener(e -> {
                displayedMonth = displayedMonth.minusMonths(1);
                renderCalendar();
            });
            nextMonth.addActionListener(e -> {
                displayedMonth = displayedMonth.plusMonths(1);
                renderCalendar();
            });
            header.add(previousMonth, BorderLayout.WEST);
            header.add(monthLabel, BorderLayout.CENTER);
            header.add(nextMonth, BorderLayout.EAST);

            JPanel calendar = new JPanel(new BorderLayout(0, 8));
            calendar.add(header, BorderLayout.NORTH);
            JPanel weekdays = new JPanel(new GridLayout(1, 7, 4, 4));
            for (String weekday : new String[]{"Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"}) {
                JLabel label = new JLabel(weekday, SwingConstants.CENTER);
                label.setForeground(UiStyle.MUTED);
                weekdays.add(label);
            }
            JPanel calendarBody = new JPanel(new BorderLayout(0, 5));
            calendarBody.add(weekdays, BorderLayout.NORTH);
            calendarBody.add(datesPanel, BorderLayout.CENTER);
            calendar.add(calendarBody, BorderLayout.CENTER);
            calendar.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            setContentPane(calendar);

            renderCalendar();
            pack();
            setResizable(false);
            setLocationRelativeTo(owner);
        }

        private void renderCalendar() {
            monthLabel.setText(displayedMonth.atDay(1).format(
                    DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("id-ID"))));
            datesPanel.removeAll();

            int leadingDays = displayedMonth.atDay(1).getDayOfWeek().getValue() - 1;
            LocalDate selectedDate;
            try {
                selectedDate = LocalDate.parse(targetField.getText().trim());
            } catch (DateTimeParseException ex) {
                selectedDate = null;
            }

            for (int i = 0; i < leadingDays; i++) {
                datesPanel.add(new JLabel(""));
            }
            for (int day = 1; day <= displayedMonth.lengthOfMonth(); day++) {
                LocalDate date = displayedMonth.atDay(day);
                JButton dateButton = new JButton(Integer.toString(day));
                dateButton.setMargin(new Insets(3, 3, 3, 3));
                dateButton.setFocusPainted(false);
                if (date.equals(selectedDate)) {
                    dateButton.setBackground(UiStyle.ACCENT);
                    dateButton.setForeground(UiStyle.WHITE);
                    dateButton.setOpaque(true);
                    dateButton.setBorderPainted(false);
                }
                dateButton.addActionListener(e -> {
                    targetField.setText(date.toString());
                    dispose();
                });
                datesPanel.add(dateButton);
            }
            while (datesPanel.getComponentCount() < 42) {
                datesPanel.add(new JLabel(""));
            }

            datesPanel.revalidate();
            datesPanel.repaint();
            pack();
        }
    }
}

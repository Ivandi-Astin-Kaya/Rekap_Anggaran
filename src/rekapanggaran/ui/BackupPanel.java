package rekapanggaran.ui;

import rekapanggaran.model.BackupEntry;
import rekapanggaran.service.BackupService;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;

public class BackupPanel extends JPanel {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss", new Locale("id", "ID"));
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("MMMM yyyy", new Locale("id", "ID"));
    private final BackupService backupService = new BackupService();
    private final Map<BackupService.Category, BackupSection> sections = new EnumMap<>(BackupService.Category.class);
    private final JLabel statusLabel = new JLabel("Memuat riwayat backup...");
    private final JProgressBar progressBar = new JProgressBar();
    private final JButton refreshButton = new JButton("Perbarui Riwayat");
    private final JTabbedPane historyTabs = new JTabbedPane();

    public BackupPanel() {
        setLayout(new BorderLayout(0, 14));
        setBackground(UiStyle.CANVAS);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 20, 20));

        JPanel heading = new JPanel(new BorderLayout(12, 0));
        heading.setOpaque(false);
        JPanel titleArea = new JPanel(new BorderLayout(0, 5));
        titleArea.setOpaque(false);
        titleArea.add(UiStyle.title("Backup", 24), BorderLayout.NORTH);
        JLabel description = new JLabel("<html>Riwayat arsip backup Harian dan Bulanan yang tersedia.</html>");
        description.setForeground(UiStyle.MUTED);
        titleArea.add(description, BorderLayout.CENTER);
        heading.add(titleArea, BorderLayout.CENTER);
        UiStyle.styleButton(refreshButton, false);
        refreshButton.addActionListener(e -> refreshHistory());
        heading.add(refreshButton, BorderLayout.EAST);

        JPanel header = new JPanel(new BorderLayout(0, 12));
        header.setOpaque(false);
        header.add(heading, BorderLayout.NORTH);
        header.add(createScheduleNotice(), BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);

        historyTabs.setFont(historyTabs.getFont().deriveFont(Font.BOLD, 13f));
        historyTabs.addTab("Harian", createSection(BackupService.Category.HARIAN));
        historyTabs.addTab("Bulanan", createSection(BackupService.Category.BULANAN));
        historyTabs.setBorder(BorderFactory.createEmptyBorder(5, 0, 0, 0));
        add(historyTabs, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.setOpaque(false);
        statusLabel.setForeground(UiStyle.MUTED);
        progressBar.setIndeterminate(true);
        progressBar.setVisible(false);
        progressBar.setPreferredSize(new Dimension(150, 12));
        footer.add(statusLabel, BorderLayout.CENTER);
        footer.add(progressBar, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        refreshHistory();
    }

    private JPanel createScheduleNotice() {
        JPanel notice = new JPanel(new BorderLayout(8, 4));
        notice.setBackground(new Color(235, 240, 253));
        notice.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, UiStyle.ACCENT),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));
        JLabel title = new JLabel("JADWAL OTOMATIS");
        title.setForeground(UiStyle.ACCENT_DARK);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 11f));
        JLabel detail = new JLabel("<html>Harian: saat startup, setiap <b>30 menit</b>, dan saat tutup normal. " +
                "Bulanan menyalin snapshot Harian valid paling awal pada bulan tersebut.<br>" +
                "Scheduler hanya bekerja saat aplikasi terbuka; mati paksa tidak menjalankan backup penutup.</html>");
        detail.setForeground(UiStyle.INK);
        notice.add(title, BorderLayout.NORTH);
        notice.add(detail, BorderLayout.CENTER);
        return notice;
    }

    private BackupSection createSection(BackupService.Category category) {
        BackupSection section = new BackupSection(category);
        sections.put(category, section);
        return section;
    }

    public void refreshHistory() {
        setBusy(true);
        statusLabel.setText("Memuat dan memeriksa arsip backup...");
        SwingWorker<Map<BackupService.Category, List<BackupEntry>>, Void> worker = new SwingWorker<>() {
            @Override
            protected Map<BackupService.Category, List<BackupEntry>> doInBackground() throws IOException {
                Map<BackupService.Category, List<BackupEntry>> history = new EnumMap<>(BackupService.Category.class);
                for (BackupService.Category category : BackupService.Category.values()) {
                    history.put(category, backupService.readHistory(category));
                }
                return history;
            }

            @Override
            protected void done() {
                try {
                    Map<BackupService.Category, List<BackupEntry>> history = get();
                    history.forEach((category, entries) -> sections.get(category).setEntries(entries));
                    statusLabel.setText("Riwayat backup telah diperbarui.");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    statusLabel.setText("Pemuatan riwayat backup terhenti.");
                } catch (ExecutionException e) {
                    statusLabel.setText("Gagal membaca riwayat backup.");
                    showError("Riwayat backup tidak dapat dimuat: " + detail(e.getCause()));
                } finally {
                    setBusy(false);
                }
            }
        };
        worker.execute();
    }

    private void setBusy(boolean busy) {
        refreshButton.setEnabled(!busy);
        sections.values().forEach(section -> section.setActionsEnabled(!busy));
    }

    private void saveSelectedBackup(BackupSection section) {
        BackupEntry entry = section.getSelectedEntry();
        if (entry == null || !"Berhasil".equals(entry.getStatus())) {
            showError("Pilih arsip ZIP yang berstatus berhasil.");
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Simpan Salinan Backup " + section.category.getDisplayName());
        chooser.setSelectedFile(entry.getPath().getFileName().toFile());
        chooser.setFileFilter(new FileNameExtensionFilter("Arsip ZIP (*.zip)", "zip"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File selectedFile = chooser.getSelectedFile();
        Path destination = selectedFile.toPath();
        if (!selectedFile.getName().toLowerCase(Locale.ROOT).endsWith(".zip")) {
            destination = destination.resolveSibling(selectedFile.getName() + ".zip");
        }
        if (Files.exists(destination)) {
            int overwrite = JOptionPane.showConfirmDialog(this,
                    "Berkas tujuan sudah ada. Apakah ingin menggantinya?\n\n" + destination,
                    "Konfirmasi Penggantian", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (overwrite != JOptionPane.YES_OPTION) return;
        }
        copyBackup(entry, destination);
    }

    private void copyBackup(BackupEntry entry, Path destination) {
        setBusy(true);
        progressBar.setVisible(true);
        statusLabel.setText("Memverifikasi dan menyimpan salinan ZIP...");

        SwingWorker<Path, Void> worker = new SwingWorker<>() {
            @Override
            protected Path doInBackground() throws IOException {
                return backupService.copyBackup(entry, destination);
            }

            @Override
            protected void done() {
                try {
                    Path savedCopy = get();
                    statusLabel.setText("Salinan backup berhasil disimpan.");
                    JOptionPane.showMessageDialog(BackupPanel.this,
                            "Salinan backup berhasil disimpan.\n\nLokasi: " + savedCopy +
                                    "\nUkuran: " + formatSize(Files.size(savedCopy)),
                            "Salinan Backup Tersimpan", JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    statusLabel.setText("Penyimpanan salinan terhenti.");
                    showError("Penyimpanan salinan terhenti sebelum selesai.");
                } catch (ExecutionException | IOException e) {
                    Throwable cause = e instanceof ExecutionException && e.getCause() != null ? e.getCause() : e;
                    statusLabel.setText("Salinan backup gagal disimpan.");
                    showError(detail(cause));
                } finally {
                    setBusy(false);
                    progressBar.setVisible(false);
                }
            }
        };
        worker.execute();
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Backup", JOptionPane.ERROR_MESSAGE);
    }

    private static String detail(Throwable error) {
        if (error == null || error.getMessage() == null || error.getMessage().isBlank()) {
            return "Penyebab tidak diketahui. Minta administrator memeriksa koneksi database dan folder backup.";
        }
        return error.getMessage();
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        String[] units = {"KB", "MB", "GB", "TB"};
        double size = bytes;
        int unit = -1;
        do {
            size /= 1024;
            unit++;
        } while (size >= 1024 && unit < units.length - 1);
        return NumberFormat.getNumberInstance(new Locale("id", "ID")).format(size) + " " + units[unit];
    }

    private final class BackupSection extends JPanel {
        private final BackupService.Category category;
        private final DefaultTableModel tableModel;
        private final JTable table;
        private final JButton saveButton = new JButton("Simpan Salinan ZIP");
        private List<BackupEntry> entries = List.of();
        private boolean actionsEnabled = true;

        private BackupSection(BackupService.Category category) {
            this.category = category;
            String[] columns = category == BackupService.Category.HARIAN
                    ? new String[]{"Tanggal", "Status", "Ukuran", "Lokasi"}
                    : new String[]{"Bulan", "Sumber Harian", "Status", "Ukuran", "Lokasi"};
            tableModel = new DefaultTableModel(columns, 0) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };
            table = new JTable(tableModel);
            setLayout(new BorderLayout(0, 10));
            setBackground(UiStyle.WHITE);
            setBorder(UiStyle.cardBorder());

            JPanel heading = new JPanel(new BorderLayout(10, 0));
            heading.setOpaque(false);
            JPanel headingText = new JPanel(new BorderLayout(0, 4));
            headingText.setOpaque(false);
            headingText.add(UiStyle.title("Backup " + category.getDisplayName(), 17), BorderLayout.NORTH);
            JLabel retention = new JLabel(category == BackupService.Category.HARIAN
                    ? "Satu arsip per tanggal · maksimal 14 arsip"
                    : "Satu arsip per bulan · maksimal 12 arsip");
            retention.setForeground(UiStyle.MUTED);
            retention.setFont(retention.getFont().deriveFont(Font.PLAIN, 12f));
            JLabel statusHelp = new JLabel("<html>Status menunjukkan ZIP lolos pemeriksaan isi, manifest, dan CRC; ini bukan uji pemulihan database.</html>");
            statusHelp.setForeground(UiStyle.MUTED);
            statusHelp.setFont(statusHelp.getFont().deriveFont(Font.PLAIN, 11f));
            JPanel details = new JPanel();
            details.setOpaque(false);
            details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));
            details.add(retention);
            if (category == BackupService.Category.BULANAN) {
                JLabel sourceHelp = new JLabel("<html>Sumber Harian adalah snapshot valid terbaru bulan tersebut.</html>");
                sourceHelp.setForeground(UiStyle.MUTED);
                sourceHelp.setFont(sourceHelp.getFont().deriveFont(Font.PLAIN, 11f));
                details.add(sourceHelp);
            }
            details.add(statusHelp);
            headingText.add(details, BorderLayout.CENTER);
            heading.add(headingText, BorderLayout.CENTER);
            add(heading, BorderLayout.NORTH);

            UiStyle.styleTable(table);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            table.getColumnModel().getColumn(0).setPreferredWidth(140);
            int statusColumn = category == BackupService.Category.HARIAN ? 1 : 2;
            int sizeColumn = statusColumn + 1;
            int locationColumn = sizeColumn + 1;
            if (category == BackupService.Category.BULANAN) {
                table.getColumnModel().getColumn(1).setPreferredWidth(180);
            }
            table.getColumnModel().getColumn(statusColumn).setPreferredWidth(90);
            table.getColumnModel().getColumn(sizeColumn).setPreferredWidth(90);
            table.getColumnModel().getColumn(locationColumn).setPreferredWidth(340);
            table.getSelectionModel().addListSelectionListener(event -> updateSaveButton());
            JScrollPane scroll = new JScrollPane(table);
            scroll.setBorder(BorderFactory.createLineBorder(UiStyle.LINE));
            add(scroll, BorderLayout.CENTER);

            JPanel footer = new JPanel(new BorderLayout(8, 0));
            footer.setOpaque(false);
            JLabel location = new JLabel("Folder arsip: backup/" + category.getDirectoryName() + "/");
            location.setForeground(UiStyle.MUTED);
            footer.add(location, BorderLayout.CENTER);
            UiStyle.styleButton(saveButton, false);
            saveButton.setEnabled(false);
            saveButton.addActionListener(e -> saveSelectedBackup(this));
            footer.add(saveButton, BorderLayout.EAST);
            add(footer, BorderLayout.SOUTH);
        }

        private void setEntries(List<BackupEntry> entries) {
            this.entries = List.copyOf(entries);
            tableModel.setRowCount(0);
            for (BackupEntry entry : entries) {
                String dateOrMonth = category == BackupService.Category.BULANAN
                        ? YearMonth.from(entry.getCreatedAt()).format(MONTH_FORMAT)
                        : entry.getCreatedAt().format(DATE_FORMAT);
                if (category == BackupService.Category.HARIAN) {
                    tableModel.addRow(new Object[]{dateOrMonth, entry.getStatus(),
                            formatSize(entry.getSizeBytes()), entry.getPath().toString()});
                } else {
                    String sourceSnapshot = entry.getSourceSnapshotAt() == null
                            ? "—" : entry.getSourceSnapshotAt().format(DATE_FORMAT);
                    tableModel.addRow(new Object[]{dateOrMonth, sourceSnapshot, entry.getStatus(),
                            formatSize(entry.getSizeBytes()), entry.getPath().toString()});
                }
            }
            long validCount = entries.stream().filter(entry -> "Berhasil".equals(entry.getStatus())).count();
            int tabIndex = category == BackupService.Category.HARIAN ? 0 : 1;
            int retentionLimit = category == BackupService.Category.HARIAN ? 14 : 12;
            historyTabs.setTitleAt(tabIndex, category.getDisplayName() + " (" + validCount + "/" + retentionLimit + ")");
            updateSaveButton();
        }

        private BackupEntry getSelectedEntry() {
            int selected = table.getSelectedRow();
            if (selected < 0) return null;
            int modelRow = table.convertRowIndexToModel(selected);
            return modelRow < 0 || modelRow >= entries.size() ? null : entries.get(modelRow);
        }

        private void setActionsEnabled(boolean enabled) {
            actionsEnabled = enabled;
            updateSaveButton();
        }

        private void updateSaveButton() {
            BackupEntry selected = getSelectedEntry();
            saveButton.setEnabled(actionsEnabled && selected != null && "Berhasil".equals(selected.getStatus()));
        }
    }
}
package rekapanggaran.ui;

import rekapanggaran.dao.KegiatanDAO;
import rekapanggaran.dao.PeriodeDAO;
import rekapanggaran.model.Kegiatan;
import rekapanggaran.model.Periode;
import rekapanggaran.service.BackupService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;

public class MainFrame extends JFrame {
    private static final String CARD_DASHBOARD = "DASHBOARD";
    private static final String CARD_KEGIATAN = "KEGIATAN";
    private static final String CARD_PERIODE = "PERIODE";
    private static final String CARD_BACKUP = "BACKUP";
    private static final String CARD_DETAIL = "DETAIL";
    private static final String DETAIL_DASHBOARD = "DASHBOARD";
    private static final String DETAIL_RENCANA = "RENCANA";
    private static final String DETAIL_REALISASI = "REALISASI";
    private static final String STUDENT_USERNAME = "student";

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentPanel = new JPanel(cardLayout);
    private final KegiatanDAO kegiatanDAO = new KegiatanDAO();
    private final PeriodeDAO periodeDAO = new PeriodeDAO();
    private final BackupService backupService = new BackupService();
    private final JComboBox<Periode> periodeSelector = new JComboBox<>();
    private final JPanel activityListPanel = new JPanel();
    private final boolean studentUser;
    private JButton dashboardNavButton;
    private JButton activitiesNavButton;
    private JButton periodeNavButton;
    private JButton backupNavButton;
    private boolean updatingPeriodeSelector;
    private Periode selectedPeriode;
    private String currentView = CARD_DASHBOARD;
    private String activeActivityName = "";
    private boolean closeBackupInProgress;

    private final DashboardPanel dashboardPanel;
    private final KegiatanPanel kegiatanPanel;
    private final PeriodePanel periodePanel;
    private final BackupPanel backupPanel;
    private final DetailAnggaranPanel detailAnggaranPanel;
    private final Set<Integer> expandedActivityIds = new HashSet<>();
    private int activeActivityId = -1;
    private String activeDetailSection = DETAIL_DASHBOARD;

    public MainFrame(String username) {
        studentUser = STUDENT_USERNAME.equalsIgnoreCase(username == null ? "" : username.trim());
        UiStyle.configureDefaults();
        setTitle("RekapAnggaran");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent event) {
                requestCloseWithBackup();
            }
        });
        setSize(1280, 820);
        setMinimumSize(new Dimension(1000, 680));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(UiStyle.CANVAS);

        dashboardPanel = new DashboardPanel();
        detailAnggaranPanel = new DetailAnggaranPanel(this::showActivityList, this::refreshDashboard, studentUser);
        if (studentUser) {
            kegiatanPanel = null;
            periodePanel = null;
            backupPanel = null;
        } else {
            kegiatanPanel = new KegiatanPanel(this::openActivity);
            kegiatanPanel.setOnDataChanged(this::refreshActivities);
            periodePanel = new PeriodePanel(this::refreshPeriodeOptions);
            backupPanel = new BackupPanel();
        }

        contentPanel.setBackground(UiStyle.CANVAS);
        contentPanel.add(dashboardPanel, CARD_DASHBOARD);
        if (kegiatanPanel != null) contentPanel.add(kegiatanPanel, CARD_KEGIATAN);
        if (periodePanel != null) contentPanel.add(periodePanel, CARD_PERIODE);
        if (backupPanel != null) contentPanel.add(backupPanel, CARD_BACKUP);
        contentPanel.add(detailAnggaranPanel, CARD_DETAIL);

        add(createSidebar(), BorderLayout.WEST);
        add(createWorkspace(), BorderLayout.CENTER);

        refreshPeriodeOptions(null);
        refreshDashboard();
        showView(CARD_DASHBOARD);
    }

    private JPanel createSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout(0, 20));
        sidebar.setPreferredSize(new Dimension(246, 0));
        sidebar.setBackground(UiStyle.WHITE);
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, UiStyle.LINE),
                new EmptyBorder(27, 17, 18, 17)
        ));

        JLabel brand = UiStyle.title("RekapAnggaran", 20);
        JPanel top = new JPanel(new BorderLayout(0, 16));
        top.setOpaque(false);
        JPanel brandArea = new JPanel(new BorderLayout());
        brandArea.setOpaque(false);
        brandArea.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiStyle.LINE),
                new EmptyBorder(0, 0, 16, 0)
        ));
        brandArea.add(brand, BorderLayout.CENTER);
        top.add(brandArea, BorderLayout.NORTH);

        JPanel mainNav = new JPanel(new GridLayout(0, 1, 0, 6));
        mainNav.setOpaque(false);
        dashboardNavButton = createNavButton("Dashboard");
        activitiesNavButton = createNavButton("Kegiatan");
        periodeNavButton = createNavButton("Periode");
        backupNavButton = studentUser ? null : createNavButton("Backup");
        activitiesNavButton.setVisible(!studentUser);
        dashboardNavButton.addActionListener(e -> {
            activeActivityId = -1;
            activeActivityName = "";
            refreshDashboard();
            showView(CARD_DASHBOARD);
        });
        activitiesNavButton.addActionListener(e -> {
            kegiatanPanel.loadData();
            showActivityList();
        });
        periodeNavButton.setVisible(!studentUser);
        periodeNavButton.addActionListener(e -> {
            periodePanel.loadData();
            showView(CARD_PERIODE);
        });
        if (backupNavButton != null) {
            backupNavButton.addActionListener(e -> {
                backupPanel.refreshHistory();
                showView(CARD_BACKUP);
            });
        }
        mainNav.add(dashboardNavButton);
        if (!studentUser) mainNav.add(activitiesNavButton);
        if (!studentUser) mainNav.add(periodeNavButton);
        if (backupNavButton != null) mainNav.add(backupNavButton);
        top.add(mainNav, BorderLayout.CENTER);

        JPanel activityHeading = new JPanel(new BorderLayout(5, 0));
        activityHeading.setOpaque(false);
        JLabel activityLabel = new JLabel("KEGIATAN TERDAFTAR");
        activityLabel.setForeground(UiStyle.MUTED);
        activityLabel.setFont(activityLabel.getFont().deriveFont(Font.BOLD, 10f));
        JButton addActivity = new JButton("+ Tambah");
        addActivity.setForeground(UiStyle.ACCENT);
        addActivity.setBackground(UiStyle.WHITE);
        addActivity.setFocusPainted(false);
        addActivity.setFont(addActivity.getFont().deriveFont(Font.BOLD, 11f));
        addActivity.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 0));
        addActivity.setContentAreaFilled(false);
        addActivity.setVisible(!studentUser);
        addActivity.addActionListener(e -> {
            showActivityList();
            kegiatanPanel.prepareNewActivity();
        });
        activityHeading.add(activityLabel, BorderLayout.WEST);
        activityHeading.add(addActivity, BorderLayout.EAST);

        activityListPanel.setLayout(new BoxLayout(activityListPanel, BoxLayout.Y_AXIS));
        activityListPanel.setOpaque(false);
        activityListPanel.setBorder(new EmptyBorder(2, 0, 0, 0));

        JPanel activitySection = new JPanel(new BorderLayout(0, 7));
        activitySection.setOpaque(false);
        activitySection.add(activityHeading, BorderLayout.NORTH);
        JScrollPane activityScroll = new JScrollPane(activityListPanel);
        activityScroll.setBorder(null);
        activityScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        activityScroll.getVerticalScrollBar().setUnitIncrement(14);
        activityScroll.getViewport().setBackground(UiStyle.WHITE);
        activityScroll.getViewport().setOpaque(false);
        activitySection.add(activityScroll, BorderLayout.CENTER);

        JPanel sidebarContent = new JPanel(new BorderLayout(0, 24));
        sidebarContent.setOpaque(false);
        sidebarContent.add(top, BorderLayout.NORTH);
        sidebarContent.add(activitySection, BorderLayout.CENTER);
        sidebar.add(sidebarContent, BorderLayout.CENTER);

        JButton signOutButton = createNavButton("Sign out");
        signOutButton.setForeground(new Color(185, 28, 28));
        signOutButton.setBackground(new Color(254, 242, 242));
        signOutButton.setContentAreaFilled(true);
        signOutButton.setOpaque(true);
        signOutButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        signOutButton.addActionListener(e -> {
            dispose();
            new LoginFrame(username -> new MainFrame(username).setVisible(true)).setVisible(true);
        });
        JPanel signOutArea = new JPanel(new BorderLayout());
        signOutArea.setOpaque(false);
        signOutArea.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UiStyle.LINE),
                new EmptyBorder(12, 0, 0, 0)
        ));
        signOutArea.add(signOutButton, BorderLayout.CENTER);
        sidebar.add(signOutArea, BorderLayout.SOUTH);
        return sidebar;
    }

    private void requestCloseWithBackup() {
        if (closeBackupInProgress) {
            return;
        }
        closeBackupInProgress = true;
        setEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        setTitle("RekapAnggaran — menyimpan snapshot sebelum keluar...");

        SwingWorker<java.nio.file.Path, Void> worker = new SwingWorker<>() {
            @Override
            protected java.nio.file.Path doInBackground() throws Exception {
                java.nio.file.Path dailyArchive = backupService.refreshDailyBackup();
                backupService.createOrUpdateMonthlyBackup();
                return dailyArchive;
            }

            @Override
            protected void done() {
                closeBackupInProgress = false;
                setEnabled(true);
                setCursor(Cursor.getDefaultCursor());
                setTitle("RekapAnggaran");
                try {
                    get();
                    exitApplication();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    handleCloseBackupFailure(e);
                } catch (ExecutionException e) {
                    handleCloseBackupFailure(e.getCause() == null ? e : e.getCause());
                }
            }
        };
        worker.execute();
    }

    private void handleCloseBackupFailure(Throwable error) {
        Object[] options = {"Coba Lagi", "Batalkan Penutupan", "Keluar Tanpa Backup"};
        String details = error.getMessage() == null || error.getMessage().isBlank()
                ? "Penyebab teknis tidak tersedia." : error.getMessage();
        int choice = JOptionPane.showOptionDialog(this,
                "Snapshot sebelum keluar gagal. Arsip valid sebelumnya tetap dipertahankan.\n\n" + details,
                "Backup Penutupan Gagal", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                null, options, options[0]);
        if (choice == 0) {
            requestCloseWithBackup();
        } else if (choice == 2) {
            int confirmation = JOptionPane.showConfirmDialog(this,
                    "Keluar tanpa snapshot terbaru? Perubahan sejak backup terakhir mungkin tidak tercakup.",
                    "Konfirmasi Keluar Tanpa Backup", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (confirmation == JOptionPane.YES_OPTION) {
                exitApplication();
            }
        }
    }

    private void exitApplication() {
        dispose();
        System.exit(0);
    }

    private JButton createNavButton(String text) {
        JButton button = new JButton(text);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setForeground(UiStyle.INK);
        button.setBackground(UiStyle.WHITE);
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setFont(button.getFont().deriveFont(Font.PLAIN, 14f));
        return button;
    }

    private JButton createSidebarLink(String text, int leftInset) {
        JButton button = new JButton(text);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setForeground(UiStyle.MUTED);
        button.setBackground(UiStyle.WHITE);
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createEmptyBorder(8, leftInset, 8, 8));
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setFont(button.getFont().deriveFont(Font.PLAIN, 13f));
        return button;
    }

    private void refreshActivityList() {
        List<Kegiatan> activities;
        try {
            activities = kegiatanDAO.findAll("", getSelectedPeriodeId());
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Gagal memuat daftar kegiatan: " + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
            return;
        }

        boolean activeActivityExists = false;
        Set<Integer> existingActivityIds = new HashSet<>();
        activityListPanel.removeAll();
        for (Kegiatan activity : activities) {
            activeActivityExists |= activity.getId() == activeActivityId;
            existingActivityIds.add(activity.getId());
            activityListPanel.add(createActivityNavigation(activity));
        }
        if (!activeActivityExists) activeActivityId = -1;
        expandedActivityIds.retainAll(existingActivityIds);
        updateSidebarNavigation();
        activityListPanel.revalidate();
        activityListPanel.repaint();
    }

    private JPanel createActivityNavigation(Kegiatan activity) {
        boolean expanded = expandedActivityIds.contains(activity.getId());
        JPanel entry = new JPanel();
        entry.setLayout(new BoxLayout(entry, BoxLayout.Y_AXIS));
        entry.setOpaque(false);
        entry.setAlignmentX(Component.LEFT_ALIGNMENT);

        boolean selectedActivity = activeActivityId == activity.getId();
        JPanel heading = new JPanel(new BorderLayout(2, 0));
        heading.setOpaque(false);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton activityLink = createSidebarLink(activity.getNamaKegiatan(), 10);
        activityLink.setForeground(selectedActivity ? UiStyle.ACCENT_DARK : UiStyle.MUTED);
        activityLink.setFont(activityLink.getFont().deriveFont(selectedActivity ? Font.BOLD : Font.PLAIN));
        activityLink.addActionListener(e -> showActivityPage(activity, DETAIL_DASHBOARD));

        heading.add(activityLink, BorderLayout.CENTER);
        if (studentUser) {
            entry.add(heading);
            entry.setMaximumSize(new Dimension(Integer.MAX_VALUE, entry.getPreferredSize().height));
            return entry;
        }

        JButton expandButton = new JButton(expanded ? "▾" : "›");
        expandButton.setForeground(UiStyle.MUTED);
        expandButton.setBackground(UiStyle.WHITE);
        expandButton.setFont(expandButton.getFont().deriveFont(Font.PLAIN, 15f));
        expandButton.setFocusPainted(false);
        expandButton.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        expandButton.setContentAreaFilled(false);
        expandButton.setOpaque(false);
        expandButton.addActionListener(e -> {
            if (!expandedActivityIds.add(activity.getId())) {
                expandedActivityIds.remove(activity.getId());
            }
            refreshActivityList();
        });
        heading.add(expandButton, BorderLayout.EAST);
        entry.add(heading);

        if (expanded) {
            JPanel subNavigation = new JPanel();
            subNavigation.setLayout(new BoxLayout(subNavigation, BoxLayout.Y_AXIS));
            subNavigation.setOpaque(false);
            subNavigation.setAlignmentX(Component.LEFT_ALIGNMENT);
            subNavigation.setBorder(new EmptyBorder(2, 8, 4, 0));
            addActivityPageLink(subNavigation, activity, "Dashboard", DETAIL_DASHBOARD);
            addActivityPageLink(subNavigation, activity, "Rancangan", DETAIL_RENCANA);
            addActivityPageLink(subNavigation, activity, "Realisasi", DETAIL_REALISASI);
            entry.add(subNavigation);
            subNavigation.setMaximumSize(new Dimension(Integer.MAX_VALUE,
                    subNavigation.getPreferredSize().height));
        }
        entry.setMaximumSize(new Dimension(Integer.MAX_VALUE, entry.getPreferredSize().height));
        return entry;
    }

    private void addActivityPageLink(JPanel parent, Kegiatan activity, String label, String section) {
        JButton pageLink = createSidebarLink(label, 24);
        boolean selected = activeActivityId == activity.getId() && section.equals(activeDetailSection);
        pageLink.setForeground(selected ? UiStyle.ACCENT_DARK : UiStyle.MUTED);
        pageLink.setFont(pageLink.getFont().deriveFont(selected ? Font.BOLD : Font.PLAIN));
        pageLink.addActionListener(e -> showActivityPage(activity, section));
        pageLink.setMaximumSize(new Dimension(Integer.MAX_VALUE, pageLink.getPreferredSize().height));
        parent.add(pageLink);
    }

    private void updateSidebarNavigation() {
        if (dashboardNavButton == null || activitiesNavButton == null || periodeNavButton == null) return;
        boolean dashboardSelected = CARD_DASHBOARD.equals(currentView);
        boolean activitiesSelected = CARD_KEGIATAN.equals(currentView);
        boolean periodeSelected = CARD_PERIODE.equals(currentView);
        boolean backupSelected = CARD_BACKUP.equals(currentView);
        setSidebarNavigationState(dashboardNavButton, dashboardSelected);
        setSidebarNavigationState(activitiesNavButton, activitiesSelected || CARD_DETAIL.equals(currentView));
        setSidebarNavigationState(periodeNavButton, periodeSelected);
        if (backupNavButton != null) setSidebarNavigationState(backupNavButton, backupSelected);
    }

    private void setSidebarNavigationState(JButton button, boolean selected) {
        button.setForeground(selected ? UiStyle.ACCENT_DARK : UiStyle.INK);
        button.setFont(button.getFont().deriveFont(selected ? Font.BOLD : Font.PLAIN, 14f));
    }

    private JPanel createWorkspace() {
        JPanel workspace = new JPanel(new BorderLayout());
        workspace.setBackground(UiStyle.CANVAS);

        JPanel periodeToolbar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        periodeToolbar.setBackground(UiStyle.WHITE);
        periodeToolbar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiStyle.LINE),
                new EmptyBorder(3, 14, 3, 14)));
        JLabel periodeLabel = new JLabel("Periode tampilan:");
        periodeLabel.setForeground(UiStyle.INK);
        periodeLabel.setFont(periodeLabel.getFont().deriveFont(Font.BOLD, 14f));
        periodeSelector.setPreferredSize(new Dimension(280, 34));
        periodeSelector.setFont(periodeSelector.getFont().deriveFont(Font.BOLD));
        periodeSelector.setForeground(UiStyle.INK);
        periodeSelector.setBackground(UiStyle.WHITE);
        periodeSelector.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(174, 184, 201)),
                BorderFactory.createEmptyBorder(3, 7, 3, 7)));
        periodeSelector.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                setFont(getFont().deriveFont(Font.BOLD));
                setForeground(isSelected ? list.getSelectionForeground() : UiStyle.INK);
                setBackground(isSelected ? list.getSelectionBackground() : UiStyle.WHITE);
                setBorder(BorderFactory.createEmptyBorder(4, 7, 4, 7));
                if (value instanceof Periode periode) {
                    setText(periode.getNamaPeriode() + " (" + periode.getKodePeriode() + ")"
                            + (periode.isStatusAktif() ? "" : " — Nonaktif"));
                } else {
                    setText("Tidak ada periode tersedia");
                }
                return this;
            }
        });
        periodeSelector.addActionListener(e -> {
            if (updatingPeriodeSelector) return;
            selectedPeriode = (Periode) periodeSelector.getSelectedItem();
            if (kegiatanPanel != null) kegiatanPanel.setPeriode(selectedPeriode);
            activeActivityId = -1;
            activeActivityName = "";
            refreshDashboard();
            if (CARD_DETAIL.equals(currentView)) showView(CARD_DASHBOARD);
        });
        periodeToolbar.add(periodeLabel);
        periodeToolbar.add(periodeSelector);
        workspace.add(periodeToolbar, BorderLayout.NORTH);

        JPanel pageContainer = new JPanel(new BorderLayout());
        pageContainer.setBackground(UiStyle.CANVAS);
        pageContainer.add(contentPanel, BorderLayout.CENTER);
        workspace.add(pageContainer, BorderLayout.CENTER);
        return workspace;
    }

    private void showView(String view) {
        if (studentUser && CARD_KEGIATAN.equals(view)) return;
        if (studentUser && CARD_PERIODE.equals(view)) return;
        if (studentUser && CARD_BACKUP.equals(view)) return;
        currentView = view;
        cardLayout.show(contentPanel, view);
        updateSidebarNavigation();
        if (CARD_DASHBOARD.equals(view)) {
            // Breadcrumb title is updated by the active page card.
            updateWindowTitle("Dashboard");
        } else if (CARD_KEGIATAN.equals(view)) {
            updateWindowTitle("Kegiatan");
        } else if (CARD_PERIODE.equals(view)) {
            updateWindowTitle("Periode");
        } else if (CARD_BACKUP.equals(view)) {
            updateWindowTitle("Backup");
        }
    }

    public Integer getSelectedPeriodeId() {
        return selectedPeriode == null ? null : selectedPeriode.getId();
    }

    private void refreshPeriodeOptions(Integer preferredId) {
        Integer idToKeep = preferredId != null ? preferredId
                : selectedPeriode == null ? null : selectedPeriode.getId();
        List<Periode> periods;
        try {
            periods = periodeDAO.findAll("");
        } catch (SQLException e) {
            updatingPeriodeSelector = true;
            periodeSelector.removeAllItems();
            selectedPeriode = null;
            updatingPeriodeSelector = false;
            JOptionPane.showMessageDialog(this, "Gagal memuat daftar periode: " + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
            return;
        }

        updatingPeriodeSelector = true;
        periodeSelector.removeAllItems();
        for (Periode periode : periods) periodeSelector.addItem(periode);

        Periode selection = null;
        if (idToKeep != null) {
            for (Periode periode : periods) {
                if (periode.getId() == idToKeep) {
                    selection = periode;
                    break;
                }
            }
        }
        if (selection == null) {
            LocalDate today = LocalDate.now();
            for (Periode periode : periods) {
                if (periode.isStatusAktif() && !today.isBefore(periode.getTanggalMulai())
                        && !today.isAfter(periode.getTanggalSelesai())) {
                    selection = periode;
                    break;
                }
            }
        }
        periodeSelector.setSelectedItem(selection);
        selectedPeriode = selection;
        updatingPeriodeSelector = false;

        if (currentView != null) {
            if (kegiatanPanel != null) kegiatanPanel.setPeriode(selectedPeriode);
            activeActivityId = -1;
            activeActivityName = "";
            refreshDashboard();
            if (CARD_DETAIL.equals(currentView)) showView(CARD_DASHBOARD);
        }
    }

    private void updateWindowTitle(String title) {
        setTitle("RekapAnggaran — " + title);
    }

    private void openActivity(Kegiatan kegiatan) {
        showActivityPage(kegiatan, DETAIL_DASHBOARD);
    }

    private void showActivityPage(Kegiatan activity, String section) {
        if (studentUser) section = DETAIL_DASHBOARD;
        activeActivityId = activity.getId();
        activeActivityName = activity.getNamaKegiatan();
        if (!studentUser) expandedActivityIds.add(activity.getId());
        activeDetailSection = section;
        detailAnggaranPanel.setKegiatan(activity,
                selectedPeriode == null ? null : selectedPeriode.getNamaPeriode());
        detailAnggaranPanel.showSection(section);
        showView(CARD_DETAIL);
        updateActivityPageTitle();
        refreshActivityList();
    }

    private void updateActivityPageTitle() {
        String pageTitle = DETAIL_RENCANA.equals(activeDetailSection) ? "Rancangan Anggaran"
                : DETAIL_REALISASI.equals(activeDetailSection) ? "Realisasi Anggaran" : "Dashboard";
        if (activeActivityId >= 0) {
            updateWindowTitle(activeActivityName + " — " + pageTitle);
        }
    }

    private void showActivityList() {
        if (studentUser) return;
        activeActivityId = -1;
        activeActivityName = "";
        showView(CARD_KEGIATAN);
        refreshActivityList();
    }

    private void refreshActivities() {
        if (studentUser) return;
        refreshActivityList();
    }

    private void refreshDashboard() {
        if (dashboardPanel != null) {
            dashboardPanel.setPeriodeId(getSelectedPeriodeId());
            dashboardPanel.setNamaPeriode(selectedPeriode == null ? null : selectedPeriode.getNamaPeriode());
            dashboardPanel.refreshData();
        }
        if (kegiatanPanel != null) kegiatanPanel.loadData();
        refreshActivityList();
    }
}
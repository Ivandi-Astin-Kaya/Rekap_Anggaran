package rekapanggaran.ui;

import javax.swing.*;
import java.awt.*;

public class MainFrame extends JFrame {
    private static final String CARD_DASHBOARD = "DASHBOARD";
    private static final String CARD_KEGIATAN = "KEGIATAN";
    private static final String CARD_DETAIL = "DETAIL";

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentPanel = new JPanel(cardLayout);

    private final DashboardPanel dashboardPanel;
    private KegiatanPanel kegiatanPanel;
    private final DetailAnggaranPanel detailAnggaranPanel;

    public MainFrame() {
        setTitle("RekapAnggaran - Aplikasi Pencatatan & Rekapitulasi Anggaran Bendahara");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1080, 720);
        setMinimumSize(new Dimension(920, 620));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        dashboardPanel = new DashboardPanel();
        detailAnggaranPanel = new DetailAnggaranPanel(() -> {
            if (kegiatanPanel != null) {
                kegiatanPanel.loadData();
            }
            cardLayout.show(contentPanel, CARD_KEGIATAN);
        });
        kegiatanPanel = new KegiatanPanel(kegiatan -> {
            detailAnggaranPanel.setKegiatan(kegiatan);
            cardLayout.show(contentPanel, CARD_DETAIL);
        });

        // Navigation Bar (North)
        JPanel navBar = new JPanel(new BorderLayout());
        navBar.setBackground(new Color(28, 45, 74));
        navBar.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JLabel lblApp = new JLabel("RekapAnggaran | Rekapitulasi Akhir Jabatan Bendahara");
        lblApp.setForeground(Color.WHITE);
        lblApp.setFont(new Font("SansSerif", Font.BOLD, 15));

        JPanel navButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        navButtons.setOpaque(false);

        JButton btnDashboard = new JButton("Dashboard Rekapitulasi");
        JButton btnKegiatan = new JButton("Kelola Kegiatan & Anggaran");

        btnDashboard.addActionListener(e -> {
            dashboardPanel.refreshData();
            cardLayout.show(contentPanel, CARD_DASHBOARD);
        });

        btnKegiatan.addActionListener(e -> {
            kegiatanPanel.loadData();
            cardLayout.show(contentPanel, CARD_KEGIATAN);
        });

        navButtons.add(btnDashboard);
        navButtons.add(btnKegiatan);

        navBar.add(lblApp, BorderLayout.WEST);
        navBar.add(navButtons, BorderLayout.EAST);

        contentPanel.add(dashboardPanel, CARD_DASHBOARD);
        contentPanel.add(kegiatanPanel, CARD_KEGIATAN);
        contentPanel.add(detailAnggaranPanel, CARD_DETAIL);

        add(navBar, BorderLayout.NORTH);
        add(contentPanel, BorderLayout.CENTER);

        dashboardPanel.refreshData();
        cardLayout.show(contentPanel, CARD_DASHBOARD);
    }
}
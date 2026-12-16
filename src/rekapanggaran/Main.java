package rekapanggaran;

import rekapanggaran.config.DatabaseInitializer;
import rekapanggaran.service.BackupScheduler;
import rekapanggaran.ui.LoginFrame;
import rekapanggaran.ui.MainFrame;

import javax.swing.*;
import java.sql.SQLException;

public class Main {
    public static void main(String[] args) {
        if (args.length == 1 && "--scheduled-backup".equals(args[0])) {
            System.err.println("Argumen --scheduled-backup tidak lagi digunakan; backup otomatis aktif " +
                    "hanya selama aplikasi berjalan.");
            return;
        }

        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        try {
            DatabaseInitializer.initialize();
        } catch (SQLException ex) {
            ex.printStackTrace();
            String detail = ex.getMessage() == null ? "Penyebab tidak diketahui." : ex.getMessage();
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "Aplikasi tidak dapat menyiapkan database sehingga halaman login tidak dibuka.\n" +
                            "Minta administrator/teknisi memeriksa layanan MySQL, konfigurasi " +
                            "config/db.properties, serta izin untuk membuat database dan tabel.\n\n" +
                            "Detail: " + detail,
                    "Database Belum Siap", JOptionPane.ERROR_MESSAGE));
            return;
        }

        BackupScheduler.start();
        SwingUtilities.invokeLater(() -> {
            new LoginFrame(username -> {
                MainFrame frame = new MainFrame(username);
                frame.setVisible(true);
            }).setVisible(true);
        });
    }
}

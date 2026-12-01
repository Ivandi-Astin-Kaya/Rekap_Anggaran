package rekapanggaran;

import rekapanggaran.config.DatabaseConfig;
import rekapanggaran.ui.MainFrame;

import javax.swing.*;
import java.sql.Connection;

public class Main {
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        SwingUtilities.invokeLater(() -> {
            try (Connection conn = DatabaseConfig.getConnection()) {
                // Koneksi berhasil diuji saat startup
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(
                        null,
                        "Gagal terhubung ke database MySQL.\n" +
                        "Pastikan layanan MySQL aktif, database sudah dibuat dari data/schema.sql,\n" +
                        "dan konfigurasi config/db.properties sesuai.\n\nDetail: " + ex.getMessage(),
                        "Kesalahan Koneksi Database",
                        JOptionPane.ERROR_MESSAGE
                );
            }
            MainFrame frame = new MainFrame();
            frame.setVisible(true);
        });
    }
}

package rekapanggaran;

import rekapanggaran.ui.LoginFrame;
import rekapanggaran.ui.MainFrame;

import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        SwingUtilities.invokeLater(() -> {
            new LoginFrame(username -> {
                MainFrame frame = new MainFrame(username);
                frame.setVisible(true);
            }).setVisible(true);
        });
    }
}

package rekapanggaran.ui;

import rekapanggaran.dao.AuthenticationDAO;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.function.Consumer;

public class LoginFrame extends JFrame {
    private static final Logger LOGGER = Logger.getLogger(LoginFrame.class.getName());
    private final AuthenticationDAO authenticationDAO = new AuthenticationDAO();
    private final Consumer<String> onAuthenticated;
    private final JTextField usernameField = new JTextField(22);
    private final JPasswordField passwordField = new JPasswordField(22);
    private final JCheckBox showPasswordCheckBox = new JCheckBox("Tampilkan password");
    private final JLabel errorLabel = new JLabel(" ");
    private final JButton loginButton = new JButton("Login");
    private final char passwordEchoChar = passwordField.getEchoChar();

    public LoginFrame(Consumer<String> onAuthenticated) {
        this.onAuthenticated = onAuthenticated;
        setTitle("Login - RekapAnggaran");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(480, 570);
        setMinimumSize(new Dimension(420, 520));
        setLocationRelativeTo(null);
        getContentPane().setBackground(new Color(246, 247, 249));
        setContentPane(createContent());
        getRootPane().setDefaultButton(loginButton);

        showPasswordCheckBox.addActionListener(event ->
                passwordField.setEchoChar(showPasswordCheckBox.isSelected() ? (char) 0 : passwordEchoChar));
        loginButton.addActionListener(event -> login());
    }

    private JPanel createContent() {
        JPanel background = new JPanel(new GridBagLayout());
        background.setBackground(new Color(246, 247, 249));
        background.setBorder(new EmptyBorder(24, 20, 24, 20));

        JPanel card = new JPanel();
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(226, 230, 235)),
                new EmptyBorder(34, 38, 34, 38)
        ));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JLabel brand = new JLabel("RekapAnggaran", new LogoIcon(), SwingConstants.CENTER);
        brand.setAlignmentX(Component.CENTER_ALIGNMENT);
        brand.setIconTextGap(14);
        brand.setFont(brand.getFont().deriveFont(Font.BOLD, 24f));
        brand.setForeground(new Color(32, 43, 60));

        JLabel heading = new JLabel("Masuk ke akun Anda");
        heading.setAlignmentX(Component.CENTER_ALIGNMENT);
        heading.setForeground(new Color(90, 102, 120));
        heading.setFont(heading.getFont().deriveFont(Font.PLAIN, 15f));

        card.add(brand);
        card.add(Box.createVerticalStrut(18));
        card.add(heading);
        card.add(Box.createVerticalStrut(30));
        addField(card, "Username", usernameField);
        card.add(Box.createVerticalStrut(16));
        addField(card, "Password", passwordField);
        showPasswordCheckBox.setOpaque(false);
        showPasswordCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        showPasswordCheckBox.setForeground(new Color(90, 102, 120));
        card.add(Box.createVerticalStrut(5));
        card.add(showPasswordCheckBox);
        card.add(Box.createVerticalStrut(18));

        errorLabel.setForeground(new Color(177, 64, 64));
        errorLabel.setFont(errorLabel.getFont().deriveFont(12f));
        errorLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        errorLabel.setPreferredSize(new Dimension(330, 34));
        errorLabel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        card.add(errorLabel);

        loginButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        loginButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        loginButton.setPreferredSize(new Dimension(330, 46));
        loginButton.setFont(loginButton.getFont().deriveFont(Font.BOLD, 15f));
        loginButton.setForeground(Color.WHITE);
        loginButton.setBackground(new Color(55, 139, 184));
        loginButton.setFocusPainted(false);
        loginButton.setBorder(BorderFactory.createEmptyBorder(11, 16, 11, 16));
        loginButton.setOpaque(true);
        card.add(loginButton);

        background.add(card);
        return background;
    }

    private void addField(JPanel card, String labelText, JComponent field) {
        JLabel label = new JLabel(labelText);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        label.setForeground(new Color(52, 63, 79));
        label.setFont(label.getFont().deriveFont(Font.BOLD, 13f));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        field.setPreferredSize(new Dimension(330, 44));
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(204, 210, 218)),
                BorderFactory.createEmptyBorder(8, 11, 8, 11)
        ));
        card.add(label);
        card.add(Box.createVerticalStrut(7));
        card.add(field);
    }

    private void login() {
        String username = usernameField.getText().trim();
        char[] password = passwordField.getPassword();
        errorLabel.setText(" ");
        if (username.isEmpty() || password.length == 0) {
            Arrays.fill(password, '\0');
            errorLabel.setText("Username dan password wajib diisi.");
            return;
        }

        setFormEnabled(false);
        errorLabel.setText("Memeriksa akun...");
        SwingWorker<Boolean, Void> worker = new SwingWorker<>() {
            @Override
            protected Boolean doInBackground() throws SQLException {
                return authenticationDAO.authenticate(username, password);
            }

            @Override
            protected void done() {
                Arrays.fill(password, '\0');
                passwordField.setText("");
                try {
                    if (get()) {
                        dispose();
                        onAuthenticated.accept(username);
                    } else {
                        errorLabel.setText("Username atau password tidak sesuai.");
                        setFormEnabled(true);
                        passwordField.requestFocusInWindow();
                    }
                } catch (Exception ex) {
                    LOGGER.log(Level.SEVERE, "Gagal memeriksa akun melalui database.", ex);
                    errorLabel.setText("Login gagal. Periksa koneksi database lalu coba lagi.");
                    setFormEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private void setFormEnabled(boolean enabled) {
        usernameField.setEnabled(enabled);
        passwordField.setEnabled(enabled);
        showPasswordCheckBox.setEnabled(enabled);
        loginButton.setEnabled(enabled);
    }

    private static final class LogoIcon implements Icon {
        private static final int SIZE = 54;

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(55, 139, 184));
            g.fillRoundRect(x, y, SIZE, SIZE, 15, 15);
            g.setColor(Color.WHITE);
            g.setFont(component.getFont().deriveFont(Font.BOLD, 23f));
            FontMetrics metrics = g.getFontMetrics();
            String initials = "RA";
            g.drawString(initials, x + (SIZE - metrics.stringWidth(initials)) / 2,
                    y + (SIZE - metrics.getHeight()) / 2 + metrics.getAscent());
            g.dispose();
        }

        @Override
        public int getIconWidth() {
            return SIZE;
        }

        @Override
        public int getIconHeight() {
            return SIZE;
        }
    }
}
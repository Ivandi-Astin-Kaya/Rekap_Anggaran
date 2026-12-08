package rekapanggaran.ui;

import rekapanggaran.dao.AuthenticationDAO;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LoginFrame extends JFrame {
    private static final Logger LOGGER = Logger.getLogger(LoginFrame.class.getName());
    private static final Color PRIMARY_BLUE = new Color(29, 78, 216);        // #1D4ED8
    private static final Color PRIMARY_BLUE_HOVER = new Color(30, 64, 175);  // #1E40AF
    private static final Color PRIMARY_BLUE_PRESSED = new Color(23, 37, 84); // #172554
    private static final Color PRIMARY_BLUE_BORDER = new Color(23, 58, 168); // #173AA8
    private static final Color PRIMARY_BLUE_DISABLED = new Color(148, 163, 184); // #94A3B8

    private final AuthenticationDAO authenticationDAO = new AuthenticationDAO();
    private final Consumer<String> onAuthenticated;
    private final JTextField usernameField = new PlaceholderTextField("Masukkan username Anda", 22);
    private final JPasswordField passwordField = new PlaceholderPasswordField("Masukkan password Anda", 22);
    private final JCheckBox showPasswordCheckBox = new JCheckBox("Tampilkan password");
    private final JLabel errorLabel = new JLabel(" ");
    private final JButton loginButton = createLoginButton("Login");
    private final char passwordEchoChar = passwordField.getEchoChar();

    public LoginFrame(Consumer<String> onAuthenticated) {
        this.onAuthenticated = onAuthenticated;
        setTitle("Login - RekapAnggaran");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(560, 700);
        setMinimumSize(new Dimension(480, 620));
        setContentPane(createContent());
        getRootPane().setDefaultButton(loginButton);
        setLocationRelativeTo(null);

        usernameField.addActionListener(event -> passwordField.requestFocusInWindow());
        showPasswordCheckBox.addActionListener(event ->
                passwordField.setEchoChar(showPasswordCheckBox.isSelected() ? (char) 0 : passwordEchoChar));
        loginButton.addActionListener(event -> login());
    }

    private JButton createLoginButton(String text) {
        JButton button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 = (Graphics2D) graphics.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                ButtonModel model = getModel();
                Color fillColor;
                if (!isEnabled()) {
                    fillColor = PRIMARY_BLUE_DISABLED;
                } else if (model.isPressed() && model.isArmed()) {
                    fillColor = PRIMARY_BLUE_PRESSED;
                } else if (model.isRollover()) {
                    fillColor = PRIMARY_BLUE_HOVER;
                } else {
                    fillColor = PRIMARY_BLUE;
                }

                g2.setColor(fillColor);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);

                g2.setColor(PRIMARY_BLUE_BORDER);
                g2.setStroke(new BasicStroke(1.2f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);

                g2.setColor(Color.WHITE);
                g2.setFont(getFont());
                FontMetrics metrics = g2.getFontMetrics();
                int textX = (getWidth() - metrics.stringWidth(getText())) / 2;
                int textY = (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent();
                g2.drawString(getText(), textX, textY);

                if (isFocusOwner() && isEnabled()) {
                    g2.setColor(new Color(255, 255, 255, 160));
                    g2.setStroke(new BasicStroke(1.2f));
                    g2.drawRoundRect(3, 3, getWidth() - 7, getHeight() - 7, 6, 6);
                }

                g2.dispose();
            }
        };

        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.setMaximumSize(new Dimension(340, 54));
        button.setPreferredSize(new Dimension(340, 54));
        button.setToolTipText(text);
        button.getAccessibleContext().setAccessibleName(text);
        button.getAccessibleContext().setAccessibleDescription("Masuk ke aplikasi RekapAnggaran");
        button.setForeground(Color.WHITE);
        button.setBackground(PRIMARY_BLUE);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setOpaque(false);
        button.setRolloverEnabled(true);
        button.setFont(button.getFont().deriveFont(Font.BOLD, 16f));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    private JPanel createContent() {
        JPanel background = new JPanel(new GridBagLayout());
        background.setBackground(new Color(241, 245, 249));
        background.setBorder(new EmptyBorder(24, 20, 24, 20));

        JPanel card = new JPanel();
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(203, 213, 225)),
                new EmptyBorder(30, 42, 34, 42)
        ));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JLabel brand = new JLabel("RekapAnggaran", SwingConstants.CENTER);
        brand.setAlignmentX(Component.CENTER_ALIGNMENT);
        brand.setFont(brand.getFont().deriveFont(Font.BOLD, 25f));
        brand.setForeground(new Color(15, 23, 42));

        JLabel heading = new JLabel("Masuk ke akun Anda");
        heading.setAlignmentX(Component.CENTER_ALIGNMENT);
        heading.setForeground(new Color(71, 85, 105));
        heading.setFont(heading.getFont().deriveFont(Font.PLAIN, 15f));

        card.add(brand);
        card.add(Box.createVerticalStrut(12));
        card.add(heading);
        card.add(Box.createVerticalStrut(34));
        styleField(usernameField);
        card.add(usernameField);
        card.add(Box.createVerticalStrut(18));
        styleField(passwordField);
        card.add(passwordField);

        showPasswordCheckBox.setOpaque(false);
        showPasswordCheckBox.setAlignmentX(Component.CENTER_ALIGNMENT);
        showPasswordCheckBox.setForeground(new Color(51, 65, 85));
        showPasswordCheckBox.setFont(showPasswordCheckBox.getFont().deriveFont(14f));
        showPasswordCheckBox.setIcon(new CheckBoxIcon(23, false));
        showPasswordCheckBox.setSelectedIcon(new CheckBoxIcon(23, true));
        showPasswordCheckBox.setBorder(new EmptyBorder(4, 6, 4, 6));
        card.add(Box.createVerticalStrut(8));
        card.add(showPasswordCheckBox);
        card.add(Box.createVerticalStrut(14));

        errorLabel.setForeground(new Color(185, 28, 28));
        errorLabel.setFont(errorLabel.getFont().deriveFont(Font.BOLD, 12f));
        errorLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        errorLabel.setHorizontalAlignment(SwingConstants.CENTER);
        errorLabel.setPreferredSize(new Dimension(340, 32));
        errorLabel.setMaximumSize(new Dimension(340, 32));
        card.add(errorLabel);

        card.add(Box.createVerticalStrut(14));
        card.add(loginButton);

        background.add(card);
        return background;
    }

    private void styleField(JComponent field) {
        field.setAlignmentX(Component.CENTER_ALIGNMENT);
        field.setMaximumSize(new Dimension(340, 50));
        field.setPreferredSize(new Dimension(340, 50));
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(148, 163, 184)),
                BorderFactory.createEmptyBorder(10, 13, 10, 13)
        ));
        field.setFont(field.getFont().deriveFont(15f));
        field.setForeground(new Color(15, 23, 42));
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
        loginButton.repaint();
    }

    private static final class PlaceholderTextField extends JTextField {
        private final String placeholder;

        private PlaceholderTextField(String placeholder, int columns) {
            super(columns);
            this.placeholder = placeholder;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (getText().isEmpty()) {
                paintPlaceholder(graphics, placeholder);
            }
        }

        private void paintPlaceholder(Graphics graphics, String text) {
            Insets insets = getInsets();
            FontMetrics metrics = graphics.getFontMetrics();
            int y = (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent();
            graphics.setColor(new Color(100, 116, 139));
            graphics.drawString(text, insets.left, y);
        }
    }

    private static final class PlaceholderPasswordField extends JPasswordField {
        private final String placeholder;

        private PlaceholderPasswordField(String placeholder, int columns) {
            super(columns);
            this.placeholder = placeholder;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (getDocument().getLength() == 0) {
                Insets insets = getInsets();
                FontMetrics metrics = graphics.getFontMetrics();
                int y = (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent();
                graphics.setColor(new Color(100, 116, 139));
                graphics.drawString(placeholder, insets.left, y);
            }
        }
    }

    private static final class CheckBoxIcon implements Icon {
        private final int size;
        private final boolean checked;

        private CheckBoxIcon(int size, boolean checked) {
            this.size = size;
            this.checked = checked;
        }

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(checked ? PRIMARY_BLUE : Color.WHITE);
            g.fillRoundRect(x + 1, y + 1, size - 2, size - 2, 5, 5);
            g.setColor(checked ? PRIMARY_BLUE : new Color(100, 116, 139));
            g.setStroke(new BasicStroke(1.7f));
            g.drawRoundRect(x + 1, y + 1, size - 2, size - 2, 5, 5);
            if (checked) {
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(x + 6, y + 12, x + 10, y + 16);
                g.drawLine(x + 10, y + 16, x + 18, y + 7);
            }
            g.dispose();
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }
}
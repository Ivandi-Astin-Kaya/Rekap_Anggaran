package rekapanggaran.ui;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.table.JTableHeader;
import java.awt.*;

final class UiStyle {
    static final Color INK = new Color(32, 43, 60);
    static final Color MUTED = new Color(112, 124, 144);
    static final Color LINE = new Color(228, 232, 238);
    static final Color CANVAS = new Color(246, 247, 249);
    static final Color ACCENT = new Color(67, 99, 210);
    static final Color ACCENT_DARK = new Color(52, 78, 177);
    static final Color GREEN = new Color(39, 131, 106);
    static final Color RED = new Color(177, 82, 73);
    static final Color WHITE = Color.WHITE;

    private UiStyle() {
    }

    static void configureDefaults() {
        Font font = new Font("SansSerif", Font.PLAIN, 14);
        UIManager.put("defaultFont", font);
        UIManager.put("Label.font", font);
        UIManager.put("Button.font", font);
        UIManager.put("TextField.font", font);
        UIManager.put("ComboBox.font", font);
        UIManager.put("Table.font", font);
        UIManager.put("Table.rowHeight", 34);
        UIManager.put("Table.background", WHITE);
        UIManager.put("Table.selectionBackground", new Color(232, 237, 251));
        UIManager.put("Table.selectionForeground", INK);
        UIManager.put("Table.gridColor", LINE);
        UIManager.put("TableHeader.background", new Color(246, 247, 249));
        UIManager.put("TableHeader.foreground", MUTED);
        UIManager.put("TabbedPane.selected", WHITE);
        UIManager.put("Panel.background", CANVAS);
    }

    static void styleButton(JButton button, boolean primary) {
        button.setFont(button.getFont().deriveFont(Font.BOLD, 13f));
        button.setForeground(primary ? WHITE : INK);
        button.setBackground(primary ? ACCENT : WHITE);
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(primary ? ACCENT : LINE),
                BorderFactory.createEmptyBorder(9, 15, 9, 15)
        ));
        if (primary) {
            button.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseEntered(java.awt.event.MouseEvent e) {
                    button.setBackground(ACCENT_DARK);
                }

                @Override
                public void mouseExited(java.awt.event.MouseEvent e) {
                    button.setBackground(ACCENT);
                }
            });
        }
    }

    static JPanel card(String title, JLabel value, Color valueColor) {
        JPanel panel = new JPanel(new BorderLayout(6, 12));
        panel.setBackground(WHITE);
        panel.setBorder(cardBorder());
        JLabel heading = new JLabel(title);
        heading.setForeground(MUTED);
        heading.setFont(heading.getFont().deriveFont(Font.PLAIN, 13f));
        value.setForeground(valueColor);
        value.setFont(value.getFont().deriveFont(Font.BOLD, 23f));
        panel.add(heading, BorderLayout.NORTH);
        panel.add(value, BorderLayout.CENTER);
        return panel;
    }

    static Border cardBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE),
                BorderFactory.createEmptyBorder(18, 19, 18, 19)
        );
    }

    static void styleTable(JTable table) {
        table.setRowHeight(36);
        table.setShowGrid(true);
        table.setShowVerticalLines(true);
        table.setShowHorizontalLines(true);
        table.setGridColor(new Color(210, 216, 225));
        table.setIntercellSpacing(new Dimension(1, 1));
        table.setSelectionBackground(new Color(232, 237, 251));
        table.setSelectionForeground(INK);
        table.setFillsViewportHeight(true);
        JTableHeader header = table.getTableHeader();
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 38));
        header.setFont(header.getFont().deriveFont(Font.BOLD, 12f));
        header.setForeground(MUTED);
        header.setBackground(new Color(246, 247, 249));
        header.setReorderingAllowed(false);
    }

    static JLabel title(String text, int size) {
        JLabel label = new JLabel(text);
        label.setForeground(INK);
        label.setFont(label.getFont().deriveFont(Font.BOLD, (float) size));
        return label;
    }
}
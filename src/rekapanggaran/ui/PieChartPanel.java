package rekapanggaran.ui;

import rekapanggaran.model.RekapRow;
import rekapanggaran.service.FormatUtil;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PieChartPanel extends JPanel {
    private static final Color[] COLORS = {
            UiStyle.ACCENT,
            new Color(111, 132, 190),
            new Color(153, 166, 199),
            new Color(187, 196, 216),
            new Color(216, 222, 234)
    };

    private List<RekapRow> data = Collections.emptyList();

    public PieChartPanel() {
        setBackground(UiStyle.WHITE);
        setPreferredSize(new Dimension(300, 240));
    }

    public void setData(List<RekapRow> rows) {
        data = rows != null ? rows : Collections.emptyList();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int diameter = Math.min(150, Math.max(100, getHeight() - 70));
        int x = 20;
        int y = Math.max(12, (getHeight() - diameter) / 2);
        int angle = 0;
        List<RekapRow> positiveData = new ArrayList<>();
        BigDecimal sum = BigDecimal.ZERO;
        for (RekapRow row : data) {
            if (row.getTotalRencana().compareTo(BigDecimal.ZERO) > 0) {
                sum = sum.add(row.getTotalRencana());
                positiveData.add(row);
            }
        }

        if (sum.compareTo(BigDecimal.ZERO) <= 0) {
            g.setColor(new Color(238, 241, 245));
            g.fillOval(x, y, diameter, diameter);
            g.setColor(UiStyle.MUTED);
            g.setFont(getFont().deriveFont(12f));
            g.drawString("Belum ada data anggaran", x + 4, y + diameter + 22);
            g.dispose();
            return;
        }

        for (int i = 0; i < positiveData.size(); i++) {
            BigDecimal amount = positiveData.get(i).getTotalRencana();
            int extent = i == positiveData.size() - 1
                    ? 360 - angle
                    : amount.multiply(BigDecimal.valueOf(360)).divide(sum, 0, RoundingMode.DOWN).intValue();
            g.setColor(COLORS[i % COLORS.length]);
            g.fillArc(x, y, diameter, diameter, angle, extent);
            angle += extent;
        }

        g.setColor(UiStyle.WHITE);
        int hole = diameter / 2;
        g.fillOval(x + (diameter - hole) / 2, y + (diameter - hole) / 2, hole, hole);
        g.setColor(UiStyle.MUTED);
        g.setFont(getFont().deriveFont(Font.BOLD, 12f));
        FontMetrics centerMetrics = g.getFontMetrics();
        g.drawString("RAB", x + (diameter - centerMetrics.stringWidth("RAB")) / 2, y + diameter / 2 + 4);

        int legendX = x + diameter + 22;
        int legendY = Math.max(22, (getHeight() - Math.min(positiveData.size(), 7) * 29) / 2);
        g.setFont(getFont().deriveFont(12f));
        int shown = Math.min(positiveData.size(), 7);
        for (int i = 0; i < shown; i++) {
            RekapRow row = positiveData.get(i);
            int rowY = legendY + i * 29;
            g.setColor(COLORS[i % COLORS.length]);
            g.fillRoundRect(legendX, rowY - 10, 10, 10, 3, 3);
            g.setColor(UiStyle.INK);
            String label = row.getLabel();
            if (label.length() > 19) label = label.substring(0, 17) + "…";
            g.drawString(label, legendX + 16, rowY);
            g.setColor(UiStyle.MUTED);
            g.drawString(FormatUtil.formatRupiah(row.getTotalRencana()), legendX + 16, rowY + 14);
        }
        if (positiveData.size() > shown) {
            g.setColor(UiStyle.MUTED);
            g.drawString("+ " + (positiveData.size() - shown) + " kategori lainnya", legendX + 16, legendY + shown * 29);
        }
        g.dispose();
    }
}
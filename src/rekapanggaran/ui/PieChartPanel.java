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
        setPreferredSize(new Dimension(380, 190));
    }

    public void setData(List<RekapRow> rows) {
        data = rows != null ? rows : Collections.emptyList();
        long count = data.stream().filter(row -> row.getTotalRencana().compareTo(BigDecimal.ZERO) > 0).count();
        setPreferredSize(new Dimension(380, Math.max(190, 32 + (int) count * 29)));
        revalidate();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int diameter = Math.min(150, Math.max(90, Math.min(getHeight() - 24, getWidth() / 3)));
        int x = 14;
        int y = Math.max(8, (getHeight() - diameter) / 2);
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
            g.setFont(getFont().deriveFont(11f));
            g.drawString("Belum ada data anggaran", x + diameter + 18, y + diameter / 2);
            g.dispose();
            return;
        }

        for (int i = 0; i < positiveData.size(); i++) {
            BigDecimal amount = positiveData.get(i).getTotalRencana();
            int extent = i == positiveData.size() - 1
                    ? 360 - angle
                    : amount.multiply(BigDecimal.valueOf(360)).divide(sum, 0, RoundingMode.DOWN).intValue();
            g.setColor(COLORS[i % COLORS.length]);
            g.fillArc(x, y, diameter, diameter, 90 - angle, -extent);
            angle += extent;
        }

        g.setColor(UiStyle.WHITE);
        int hole = diameter / 2;
        g.fillOval(x + (diameter - hole) / 2, y + (diameter - hole) / 2, hole, hole);
        g.setColor(UiStyle.MUTED);
        g.setFont(getFont().deriveFont(9f));
        FontMetrics centerMetrics = g.getFontMetrics();
        String centerTitle = "Total RAB";
        g.drawString(centerTitle, x + (diameter - centerMetrics.stringWidth(centerTitle)) / 2,
                y + diameter / 2 - 2);
        g.setColor(UiStyle.INK);
        g.setFont(getFont().deriveFont(Font.BOLD, 9f));
        String centerValue = FormatUtil.formatRupiah(sum);
        FontMetrics valueMetrics = g.getFontMetrics();
        g.drawString(centerValue, x + (diameter - valueMetrics.stringWidth(centerValue)) / 2,
                y + diameter / 2 + 11);

        int legendX = x + diameter + 22;
        int legendY = Math.max(20, (getHeight() - positiveData.size() * 29) / 2 + 12);
        Font labelFont = getFont().deriveFont(10f);
        Font amountFont = getFont().deriveFont(9f);
        int legendTextWidth = Math.max(0, getWidth() - legendX - 23);
        for (int i = 0; i < positiveData.size(); i++) {
            RekapRow row = positiveData.get(i);
            int rowY = legendY + i * 29;
            g.setColor(COLORS[i % COLORS.length]);
            g.fillRoundRect(legendX, rowY - 8, 8, 8, 3, 3);
            g.setFont(labelFont);
            g.setColor(UiStyle.INK);
            String label = fitText(g.getFontMetrics(), row.getLabel(), legendTextWidth);
            g.drawString(label, legendX + 13, rowY);
            g.setColor(UiStyle.MUTED);
            g.setFont(amountFont);
            int percentage = row.getTotalRencana().multiply(BigDecimal.valueOf(100))
                    .divide(sum, 0, RoundingMode.HALF_UP).intValue();
            String amount = FormatUtil.formatRupiah(row.getTotalRencana()) + " (" + percentage + "%)";
            g.drawString(fitText(g.getFontMetrics(), amount, legendTextWidth), legendX + 13, rowY + 12);
        }
        g.dispose();
    }

    private String fitText(FontMetrics metrics, String text, int maxWidth) {
        if (metrics.stringWidth(text) <= maxWidth) return text;
        String ellipsis = "…";
        int end = text.length();
        while (end > 0 && metrics.stringWidth(text.substring(0, end) + ellipsis) > maxWidth) {
            end--;
        }
        return end == 0 ? "" : text.substring(0, end) + ellipsis;
    }
}
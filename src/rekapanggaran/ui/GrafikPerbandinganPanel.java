package rekapanggaran.ui;

import rekapanggaran.model.RekapRow;
import rekapanggaran.service.FormatUtil;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

public class GrafikPerbandinganPanel extends JPanel {
    private List<RekapRow> data = Collections.emptyList();
    private String judul = "Perbandingan Rencana vs Realisasi";
    private boolean horizontalBars;

    public GrafikPerbandinganPanel() {
        setPreferredSize(new Dimension(800, 230));
        setBackground(UiStyle.WHITE);
        setBorder(UiStyle.cardBorder());
    }

    public void setData(List<RekapRow> data, String judul) {
        this.data = data != null ? data : Collections.emptyList();
        this.judul = judul;
        updatePreferredSize();
        repaint();
    }

    public void setHorizontalBars(boolean horizontalBars) {
        this.horizontalBars = horizontalBars;
        updatePreferredSize();
    }

    private void updatePreferredSize() {
        if (horizontalBars) {
            setPreferredSize(new Dimension(800, 14 + Math.max(1, data.size()) * 48));
            revalidate();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int width = getWidth();
        int height = getHeight();

        if (horizontalBars) {
            paintHorizontalBars(g2, width, height);
            g2.dispose();
            return;
        }

        // Judul & Legenda
        g2.setFont(new Font("SansSerif", Font.BOLD, 13));
        g2.setColor(UiStyle.INK);
        g2.drawString(judul, 16, 22);

        Color colorRencana = UiStyle.ACCENT;
        Color colorRealisasi = new Color(151, 162, 181);

        int legendX = width - 220;
        g2.setColor(colorRencana);
        g2.fillRect(legendX, 11, 12, 12);
        g2.setColor(UiStyle.MUTED);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.drawString("Rencana (RAB)", legendX + 18, 21);

        g2.setColor(colorRealisasi);
        g2.fillRect(legendX + 110, 11, 12, 12);
        g2.setColor(UiStyle.MUTED);
        g2.drawString("Realisasi", legendX + 128, 21);

        if (data.isEmpty()) {
            g2.setColor(UiStyle.MUTED);
            g2.setFont(new Font("SansSerif", Font.ITALIC, 12));
            g2.drawString("Belum ada data anggaran untuk ditampilkan pada grafik.", 16, height / 2);
            g2.dispose();
            return;
        }

        int leftPad = 95;
        int rightPad = 24;
        int topPad = 42;
        int bottomPad = 42;
        int chartW = Math.max(100, width - leftPad - rightPad);
        int chartH = Math.max(60, height - topPad - bottomPad);

        BigDecimal maxVal = BigDecimal.ONE;
        for (RekapRow row : data) {
            if (row.getTotalRencana().compareTo(maxVal) > 0) maxVal = row.getTotalRencana();
            if (row.getTotalRealisasi().compareTo(maxVal) > 0) maxVal = row.getTotalRealisasi();
        }
        double maxDouble = maxVal.doubleValue();

        // Garis bantu horizontal (3 tingkat)
        g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
        for (int i = 0; i <= 2; i++) {
            int y = topPad + chartH - (int) ((chartH * i) / 2.0);
            g2.setColor(UiStyle.LINE);
            g2.drawLine(leftPad, y, leftPad + chartW, y);

            BigDecimal tickVal = BigDecimal.valueOf((maxDouble * i) / 2.0);
            g2.setColor(UiStyle.MUTED);
            g2.drawString(FormatUtil.formatRupiah(tickVal), 8, y + 4);
        }

        // Batang berpasangan
        int count = Math.min(data.size(), 10); // Tampilkan hingga 10 kategori/kegiatan teratas
        int groupWidth = chartW / count;
        int barWidth = Math.max(10, Math.min(28, (groupWidth - 18) / 2));

        for (int i = 0; i < count; i++) {
            RekapRow row = data.get(i);
            int groupX = leftPad + i * groupWidth + (groupWidth - (barWidth * 2 + 4)) / 2;

            double rVal = row.getTotalRencana().doubleValue();
            double aVal = row.getTotalRealisasi().doubleValue();

            int rHeight = (int) Math.round((rVal / maxDouble) * chartH);
            int aHeight = (int) Math.round((aVal / maxDouble) * chartH);

            int yR = topPad + chartH - rHeight;
            int yA = topPad + chartH - aHeight;

            g2.setColor(colorRencana);
            g2.fillRect(groupX, yR, barWidth, rHeight);

            g2.setColor(colorRealisasi);
            g2.fillRect(groupX + barWidth + 4, yA, barWidth, aHeight);

            // Label sumbu X
            String label = row.getLabel();
            if (label.length() > 14) {
                label = label.substring(0, 12) + "..";
            }
            g2.setColor(UiStyle.INK);
            g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
            FontMetrics fm = g2.getFontMetrics();
            int labelW = fm.stringWidth(label);
            int labelX = leftPad + i * groupWidth + (groupWidth - labelW) / 2;
            g2.drawString(label, Math.max(leftPad, labelX), topPad + chartH + 18);
        }

        // Sumbu X utama
        g2.setColor(UiStyle.LINE);
        g2.drawLine(leftPad, topPad + chartH, leftPad + chartW, topPad + chartH);

        g2.dispose();
    }

    private void paintHorizontalBars(Graphics2D g2, int width, int height) {
        if (data.isEmpty()) {
            g2.setColor(UiStyle.MUTED);
            g2.setFont(new Font("SansSerif", Font.ITALIC, 12));
            g2.drawString("Belum ada data anggaran untuk ditampilkan.", 8, Math.max(24, height / 2));
            return;
        }

        BigDecimal maxValue = BigDecimal.ZERO;
        for (RekapRow row : data) {
            if (row.getTotalRencana().compareTo(maxValue) > 0) maxValue = row.getTotalRencana();
            if (row.getTotalRealisasi().compareTo(maxValue) > 0) maxValue = row.getTotalRealisasi();
        }
        if (maxValue.compareTo(BigDecimal.ZERO) <= 0) maxValue = BigDecimal.ONE;

        int leftPad = Math.min(190, Math.max(120, width / 4));
        int rightPad = 112;
        int chartWidth = Math.max(1, width - leftPad - rightPad - 8);
        int rowHeight = Math.max(32, Math.min(52, (height - 8) / data.size()));
        int barHeight = Math.max(5, Math.min(8, (rowHeight - 14) / 2));
        Font valueFont = new Font("SansSerif", Font.PLAIN, 10);
        Font labelFont = new Font("SansSerif", Font.PLAIN, 11);

        for (int i = 0; i < data.size(); i++) {
            RekapRow row = data.get(i);
            int rowTop = 4 + i * rowHeight;
            int labelBaseline = rowTop + rowHeight / 2 + 4;
            String label = fitText(g2, labelFont, row.getLabel(), leftPad - 18);
            g2.setFont(labelFont);
            g2.setColor(UiStyle.INK);
            g2.drawString(label, 2, labelBaseline);

            int plannedWidth = (int) Math.round(row.getTotalRencana().doubleValue()
                    / maxValue.doubleValue() * chartWidth);
            int actualWidth = (int) Math.round(row.getTotalRealisasi().doubleValue()
                    / maxValue.doubleValue() * chartWidth);
            int plannedY = rowTop + 4;
            int actualY = plannedY + barHeight + 4;

            g2.setColor(UiStyle.ACCENT_DARK);
            g2.fillRoundRect(leftPad, plannedY, Math.max(0, plannedWidth), barHeight, 5, 5);
            g2.setColor(UiStyle.GREEN);
            g2.fillRoundRect(leftPad, actualY, Math.max(0, actualWidth), barHeight, 5, 5);

            g2.setFont(valueFont);
            g2.setColor(UiStyle.MUTED);
            int valueX = leftPad + chartWidth + 6;
            int valueWidth = Math.max(0, width - valueX - 2);
            g2.drawString(fitText(g2, valueFont, FormatUtil.formatRupiah(row.getTotalRencana()), valueWidth),
                    valueX, plannedY + barHeight);
            g2.drawString(fitText(g2, valueFont, FormatUtil.formatRupiah(row.getTotalRealisasi()), valueWidth),
                    valueX, actualY + barHeight);

            if (i < data.size() - 1) {
                g2.setColor(UiStyle.LINE);
                g2.drawLine(0, rowTop + rowHeight - 1, width, rowTop + rowHeight - 1);
            }
        }
    }

    private String fitText(Graphics2D g2, Font font, String text, int maxWidth) {
        g2.setFont(font);
        FontMetrics metrics = g2.getFontMetrics();
        if (metrics.stringWidth(text) <= maxWidth) return text;
        String ellipsis = "…";
        int end = text.length();
        while (end > 0 && metrics.stringWidth(text.substring(0, end) + ellipsis) > maxWidth) {
            end--;
        }
        return end == 0 ? "" : text.substring(0, end) + ellipsis;
    }
}

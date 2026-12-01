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

    public GrafikPerbandinganPanel() {
        setPreferredSize(new Dimension(800, 230));
        setBackground(Color.WHITE);
        setBorder(BorderFactory.createLineBorder(new Color(210, 214, 220)));
    }

    public void setData(List<RekapRow> data, String judul) {
        this.data = data != null ? data : Collections.emptyList();
        this.judul = judul;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int width = getWidth();
        int height = getHeight();

        // Judul & Legenda
        g2.setFont(new Font("SansSerif", Font.BOLD, 13));
        g2.setColor(new Color(33, 37, 41));
        g2.drawString(judul, 16, 22);

        Color colorRencana = new Color(41, 98, 255);
        Color colorRealisasi = new Color(0, 168, 107);

        int legendX = width - 220;
        g2.setColor(colorRencana);
        g2.fillRect(legendX, 11, 12, 12);
        g2.setColor(Color.DARK_GRAY);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.drawString("Rencana (RAB)", legendX + 18, 21);

        g2.setColor(colorRealisasi);
        g2.fillRect(legendX + 110, 11, 12, 12);
        g2.setColor(Color.DARK_GRAY);
        g2.drawString("Realisasi", legendX + 128, 21);

        if (data.isEmpty()) {
            g2.setColor(Color.GRAY);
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
            g2.setColor(new Color(230, 233, 238));
            g2.drawLine(leftPad, y, leftPad + chartW, y);

            BigDecimal tickVal = BigDecimal.valueOf((maxDouble * i) / 2.0);
            g2.setColor(new Color(90, 95, 105));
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
            g2.setColor(new Color(45, 50, 58));
            g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
            FontMetrics fm = g2.getFontMetrics();
            int labelW = fm.stringWidth(label);
            int labelX = leftPad + i * groupWidth + (groupWidth - labelW) / 2;
            g2.drawString(label, Math.max(leftPad, labelX), topPad + chartH + 18);
        }

        // Sumbu X utama
        g2.setColor(new Color(160, 165, 175));
        g2.drawLine(leftPad, topPad + chartH, leftPad + chartW, topPad + chartH);

        g2.dispose();
    }
}

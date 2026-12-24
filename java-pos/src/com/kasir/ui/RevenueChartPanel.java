package com.kasir.ui;

import com.kasir.report.ReportGenerator.RevenueSummary;
import com.kasir.report.ReportGenerator.TopMenuStat;
import com.kasir.util.FormatUtil;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import javax.swing.JPanel;

/** Komponen Java 2D custom untuk menggambar grafik perbandingan Tunai/QRIS dan menu terlaris. */
public class RevenueChartPanel extends JPanel {
    private RevenueSummary summary;

    public RevenueChartPanel() {
        setPreferredSize(new Dimension(560, 220));
        setBackground(Theme.CARD);
    }

    public void setSummary(RevenueSummary summary) {
        this.summary = summary;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            g2.setColor(Theme.CARD);
            g2.fill(new RoundRectangle2D.Double(0, 0, w - 1, h - 1, 14, 14));
            g2.setColor(Theme.BORDER_WARM);
            g2.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 2, h - 2, 14, 14));

            g2.setFont(new Font("SansSerif", Font.BOLD, 14));
            g2.setColor(Theme.TEXT_DARK);
            g2.drawString("Grafik Omzet Metode Bayar & Menu Terlaris (Java 2D)", 16, 26);

            if (summary == null || summary.totalOmzet() <= 0) {
                g2.setFont(Theme.FONT_BODY);
                g2.setColor(Theme.TEXT_MUTED);
                g2.drawString("Belum ada transaksi valid untuk ditampilkan pada grafik.", 16, h / 2);
                return;
            }

            // Left panel: Tunai vs QRIS vertical bar chart
            int leftW = Math.max(200, w / 3);
            int baseY = h - 38;
            int maxBarH = Math.max(50, baseY - 62);
            int maxPay = Math.max(1, Math.max(summary.totalTunai(), summary.totalQris()));

            drawVerticalBar(g2, 40, baseY, 54, maxBarH, summary.totalTunai(), maxPay,
                    new Color(0x04, 0x78, 0x57), new Color(0x10, 0xB9, 0x81), "Tunai");
            drawVerticalBar(g2, 118, baseY, 54, maxBarH, summary.totalQris(), maxPay,
                    new Color(0x92, 0x40, 0x0E), new Color(0xD9, 0x77, 0x06), "QRIS");

            g2.setColor(Theme.BORDER_WARM);
            g2.drawLine(leftW, 44, leftW, h - 18);

            // Right panel: Top menu horizontal bar chart
            int rightX = leftW + 22;
            int rightW = Math.max(120, w - rightX - 24);
            List<TopMenuStat> top = summary.topMenus();
            int limit = Math.min(4, top.size());
            int maxRev = 1;
            for (int i = 0; i < limit; i++) {
                maxRev = Math.max(maxRev, top.get(i).revenue());
            }

            int rowY = 58;
            for (int i = 0; i < limit; i++) {
                TopMenuStat stat = top.get(i);
                int barMax = Math.max(60, rightW - 140);
                int barW = (int) Math.round((stat.revenue() / (double) maxRev) * barMax);

                g2.setFont(new Font("SansSerif", Font.BOLD, 12));
                g2.setColor(Theme.TEXT_DARK);
                String name = stat.name().length() > 26 ? stat.name().substring(0, 24) + ".." : stat.name();
                g2.drawString(name + " (" + stat.qty() + "x)", rightX, rowY);

                g2.setColor(new Color(0xF3, 0xEC, 0xDE));
                g2.fill(new RoundRectangle2D.Double(rightX, rowY + 6, barMax, 14, 7, 7));

                GradientPaint gp = new GradientPaint(
                        rightX, rowY + 6, Theme.PRIMARY,
                        rightX + Math.max(10, barW), rowY + 6, new Color(0xD9, 0x77, 0x06)
                );
                g2.setPaint(gp);
                g2.fill(new RoundRectangle2D.Double(rightX, rowY + 6, Math.max(6, barW), 14, 7, 7));

                g2.setColor(Theme.PRIMARY_DARK);
                g2.setFont(new Font("SansSerif", Font.BOLD, 11));
                g2.drawString(FormatUtil.formatRupiah(stat.revenue()), rightX + barMax + 10, rowY + 17);

                rowY += 38;
            }
        } finally {
            g2.dispose();
        }
    }

    private void drawVerticalBar(Graphics2D g2, int x, int baseY, int barW, int maxH,
                                 int value, int maxVal, Color c1, Color c2, String label) {
        int barH = value <= 0 ? 4 : (int) Math.round((value / (double) maxVal) * maxH);
        int topY = baseY - barH;

        g2.setPaint(new GradientPaint(x, topY, c2, x, baseY, c1));
        g2.fill(new RoundRectangle2D.Double(x, topY, barW, barH, 10, 10));

        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        g2.setColor(Theme.TEXT_DARK);
        String valText = FormatUtil.formatRupiah(value);
        int tw = g2.getFontMetrics().stringWidth(valText);
        g2.drawString(valText, x + (barW - tw) / 2, topY - 6);

        g2.setFont(new Font("SansSerif", Font.BOLD, 12));
        g2.setColor(Theme.TEXT_MUTED);
        int lw = g2.getFontMetrics().stringWidth(label);
        g2.drawString(label, x + (barW - lw) / 2, baseY + 18);
    }
}

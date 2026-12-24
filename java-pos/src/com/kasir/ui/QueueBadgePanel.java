package com.kasir.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JPanel;

/** Kartu nomor antrean custom berbasis Java 2D untuk Layar Antrean Pelanggan. */
public class QueueBadgePanel extends JPanel {
    private final String queueNumber;
    private final boolean ready;

    public QueueBadgePanel(String queueNumber, boolean ready) {
        this.queueNumber = queueNumber;
        this.ready = ready;
        setOpaque(false);
        setPreferredSize(new Dimension(180, 96));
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
            Color top = ready ? new Color(0x10, 0xB9, 0x81) : new Color(0x29, 0x25, 0x24);
            Color bot = ready ? new Color(0x05, 0x96, 0x69) : new Color(0x1C, 0x19, 0x17);
            Color border = ready ? new Color(0x6E, 0xE7, 0xB7) : Theme.AMBER_GLOW;
            Color text = ready ? Color.WHITE : new Color(0xFC, 0xD3, 0x4D);

            g2.setPaint(new GradientPaint(0, 0, top, 0, h, bot));
            g2.fill(new RoundRectangle2D.Double(2, 2, w - 4, h - 4, 18, 18));

            g2.setColor(border);
            g2.draw(new RoundRectangle2D.Double(2.5, 2.5, w - 5, h - 5, 18, 18));

            g2.setFont(new Font("SansSerif", Font.BOLD, 38));
            g2.setColor(text);
            FontMetrics fm = g2.getFontMetrics();
            int tx = (w - fm.stringWidth(queueNumber)) / 2;
            int ty = ((h - fm.getHeight()) / 2) + fm.getAscent();
            g2.drawString(queueNumber, tx, ty);
        } finally {
            g2.dispose();
        }
    }
}

package com.kasir.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.border.Border;

public final class Theme {
    public static final Color BG_WARM = new Color(0xFF, 0xFB, 0xF2);
    public static final Color CARD = Color.WHITE;
    public static final Color BORDER_WARM = new Color(0xE7, 0xDC, 0xC8);
    public static final Color PRIMARY = new Color(0x92, 0x40, 0x0E);
    public static final Color PRIMARY_DARK = new Color(0x78, 0x35, 0x0F);
    public static final Color AMBER_SOFT = new Color(0xFE, 0xF3, 0xC7);
    public static final Color TEXT_DARK = new Color(0x1C, 0x19, 0x17);
    public static final Color TEXT_MUTED = new Color(0x57, 0x53, 0x4E);
    public static final Color EMERALD = new Color(0x04, 0x78, 0x57);
    public static final Color EMERALD_BRIGHT = new Color(0x10, 0xB9, 0x81);
    public static final Color EMERALD_SOFT = new Color(0xEC, 0xFD, 0xF5);
    public static final Color DANGER = new Color(0xDC, 0x26, 0x26);
    public static final Color DANGER_SOFT = new Color(0xFE, 0xF2, 0xF2);

    // Dark KDS & Queue display palette
    public static final Color DARK_BG = new Color(0x0C, 0x0A, 0x09);
    public static final Color DARK_CARD = new Color(0x1C, 0x19, 0x17);
    public static final Color DARK_BORDER = new Color(0x29, 0x25, 0x24);
    public static final Color DARK_TEXT = new Color(0xFA, 0xFA, 0xF9);
    public static final Color DARK_MUTED = new Color(0xA8, 0xA2, 0x9E);
    public static final Color AMBER_GLOW = new Color(0xF5, 0x9E, 0x0B);

    public static final Font FONT_TITLE = new Font("SansSerif", Font.BOLD, 20);
    public static final Font FONT_HEADING = new Font("SansSerif", Font.BOLD, 15);
    public static final Font FONT_BODY = new Font("SansSerif", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("SansSerif", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("SansSerif", Font.PLAIN, 12);

    private Theme() {
    }

    public static Border cardBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_WARM, 1, true),
                BorderFactory.createEmptyBorder(14, 14, 14, 14)
        );
    }

    public static JButton primaryButton(String text) {
        return styleButton(text, PRIMARY, Color.WHITE, null);
    }

    public static JButton emeraldButton(String text) {
        return styleButton(text, EMERALD, Color.WHITE, null);
    }

    public static JButton dangerButton(String text) {
        return styleButton(text, DANGER, Color.WHITE, null);
    }

    public static JButton outlineButton(String text) {
        return styleButton(text, Color.WHITE, TEXT_DARK, BORDER_WARM);
    }

    public static JButton darkButton(String text) {
        return styleButton(text, new Color(0x29, 0x25, 0x24), DARK_TEXT, new Color(0x44, 0x40, 0x3C));
    }

    private static JButton styleButton(String text, Color bg, Color fg, Color borderColor) {
        JButton btn = new JButton(text);
        btn.setFont(FONT_BOLD);
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Border inner = BorderFactory.createEmptyBorder(8, 14, 8, 14);
        if (borderColor != null) {
            btn.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(borderColor, 1, true), inner));
        } else {
            btn.setBorder(inner);
        }
        return btn;
    }

    public static void styleTable(JTable table) {
        table.setFont(FONT_BODY);
        table.setRowHeight(30);
        table.setFillsViewportHeight(true);
        table.setBackground(Color.WHITE);
        table.setShowVerticalLines(false);
        table.setGridColor(new Color(0xEE, 0xE7, 0xDA));
        table.setSelectionBackground(AMBER_SOFT);
        table.setSelectionForeground(TEXT_DARK);
        table.getTableHeader().setFont(FONT_BOLD);
        table.getTableHeader().setBackground(new Color(0xF5, 0xEE, 0xDF));
        table.getTableHeader().setForeground(TEXT_DARK);
        table.getTableHeader().setReorderingAllowed(false);
    }

    public static void pad(JComponent comp, int top, int left, int bottom, int right) {
        comp.setBorder(BorderFactory.createEmptyBorder(top, left, bottom, right));
    }
}

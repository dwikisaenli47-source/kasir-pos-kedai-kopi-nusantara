package com.kasir.ui;

import com.kasir.model.Order;
import com.kasir.model.OrderItem;
import com.kasir.model.OrderStatus;
import com.kasir.service.PosService;
import com.kasir.util.FormatUtil;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.Timer;

public class DapurPanel extends JPanel {
    private final PosService posService;
    private final JPanel gridPanel = new JPanel(new GridLayout(0, 3, 14, 14));
    private final JLabel countLabel = new JLabel("Antrean masak aktif: 0 pesanan");
    private final JPanel undoBar = new JPanel(new BorderLayout(10, 0));
    private final JLabel undoLabel = new JLabel();
    private final JButton undoBtn = Theme.primaryButton("Urungkan (5d)");

    private String lastReadyId;
    private String lastReadyQueue;
    private int undoSecondsLeft = 0;
    private final Timer undoTimer;

    public DapurPanel(PosService posService) {
        this.posService = posService;
        setLayout(new BorderLayout(12, 12));
        setBackground(Theme.DARK_BG);
        Theme.pad(this, 14, 16, 14, 16);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel title = new JLabel("Tablet Dapur (Kitchen Display System)");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.DARK_TEXT);
        countLabel.setFont(Theme.FONT_BODY);
        countLabel.setForeground(Theme.AMBER_GLOW);
        JPanel titleWrap = new JPanel(new GridLayout(2, 1));
        titleWrap.setOpaque(false);
        titleWrap.add(title);
        titleWrap.add(countLabel);

        JButton refreshBtn = Theme.darkButton("Sinkronkan");
        refreshBtn.addActionListener(e -> refreshData());
        top.add(titleWrap, BorderLayout.WEST);
        top.add(refreshBtn, BorderLayout.EAST);

        gridPanel.setBackground(Theme.DARK_BG);
        JPanel gridWrap = new JPanel(new BorderLayout());
        gridWrap.setBackground(Theme.DARK_BG);
        gridWrap.add(gridPanel, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(gridWrap);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(Theme.DARK_BG);

        undoBar.setBackground(new Color(0x29, 0x25, 0x24));
        undoBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.AMBER_GLOW, 1, true),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)
        ));
        undoLabel.setFont(Theme.FONT_BOLD);
        undoLabel.setForeground(Theme.DARK_TEXT);
        undoBtn.addActionListener(e -> onUndo());
        undoBar.add(undoLabel, BorderLayout.CENTER);
        undoBar.add(undoBtn, BorderLayout.EAST);
        undoBar.setVisible(false);

        undoTimer = new Timer(1000, e -> {
            undoSecondsLeft--;
            if (undoSecondsLeft <= 0) {
                undoBar.setVisible(false);
                ((Timer) e.getSource()).stop();
            } else {
                undoBtn.setText("Urungkan (" + undoSecondsLeft + "d)");
            }
        });

        add(top, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(undoBar, BorderLayout.SOUTH);

        refreshData();
    }

    public void refreshData() {
        List<Order> orders = new ArrayList<>();
        try {
            orders.addAll(posService.getTodayOrdersByStatus(OrderStatus.PREPARING, true));
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Gagal memuat antrean dapur: " + ex.getMessage());
            return;
        }

        countLabel.setText("Antrean masak aktif: " + orders.size() + " pesanan");
        gridPanel.removeAll();
        if (orders.isEmpty()) {
            JLabel empty = new JLabel("Semua pesanan sudah selesai dimasak.", SwingConstants.CENTER);
            empty.setFont(Theme.FONT_HEADING);
            empty.setForeground(Theme.DARK_MUTED);
            gridPanel.add(empty);
        } else {
            for (Order order : orders) {
                gridPanel.add(buildOrderCard(order));
            }
        }
        gridPanel.revalidate();
        gridPanel.repaint();
    }

    private JPanel buildOrderCard(Order order) {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setPreferredSize(new java.awt.Dimension(320, 220));
        card.setBackground(Theme.DARK_CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.DARK_BORDER, 1, true),
                BorderFactory.createEmptyBorder(14, 14, 14, 14)
        ));

        JPanel hdr = new JPanel(new BorderLayout());
        hdr.setOpaque(false);
        JLabel qLbl = new JLabel(order.getQueueNumber());
        qLbl.setFont(new Font("SansSerif", Font.BOLD, 30));
        qLbl.setForeground(Theme.AMBER_GLOW);
        JLabel timeLbl = new JLabel(FormatUtil.formatWibTime(order.getCreatedAt()));
        timeLbl.setFont(Theme.FONT_SMALL);
        timeLbl.setForeground(Theme.DARK_MUTED);
        hdr.add(qLbl, BorderLayout.WEST);
        hdr.add(timeLbl, BorderLayout.EAST);

        JPanel itemsPanel = new JPanel();
        itemsPanel.setOpaque(false);
        itemsPanel.setLayout(new BoxLayout(itemsPanel, BoxLayout.Y_AXIS));
        for (OrderItem item : order.getItems()) {
            JLabel line = new JLabel(item.getQty() + "x  " + item.getName());
            line.setFont(new Font("SansSerif", Font.BOLD, 14));
            line.setForeground(Theme.DARK_TEXT);
            itemsPanel.add(line);
            if (!item.getNote().isEmpty()) {
                JLabel note = new JLabel("  Catatan: " + item.getNote() + "  ");
                note.setOpaque(true);
                note.setBackground(new Color(0x78, 0x35, 0x0F));
                note.setForeground(new Color(0xFE, 0xF3, 0xC7));
                note.setFont(new Font("SansSerif", Font.BOLD, 12));
                itemsPanel.add(Box.createVerticalStrut(3));
                itemsPanel.add(note);
            }
            itemsPanel.add(Box.createVerticalStrut(8));
        }

        JButton readyBtn = Theme.emeraldButton("Siap Diambil");
        readyBtn.addActionListener(e -> onMarkReady(order));

        card.add(hdr, BorderLayout.NORTH);
        card.add(itemsPanel, BorderLayout.CENTER);
        card.add(readyBtn, BorderLayout.SOUTH);
        return card;
    }

    private void onMarkReady(Order order) {
        try {
            posService.markReady(order);
            lastReadyId = order.getId();
            lastReadyQueue = order.getQueueNumber();
            undoSecondsLeft = 5;
            undoLabel.setText("Antrean " + lastReadyQueue + " ditandai Siap Diambil.");
            undoBtn.setText("Urungkan (5d)");
            undoBar.setVisible(true);
            undoTimer.restart();
            refreshData();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Gagal menandai siap: " + ex.getMessage());
        }
    }

    private void onUndo() {
        if (lastReadyId == null) return;
        undoTimer.stop();
        undoBar.setVisible(false);
        try {
            posService.undoReady(lastReadyId, lastReadyQueue);
            refreshData();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Gagal mengembalikan status: " + ex.getMessage());
        }
    }
}

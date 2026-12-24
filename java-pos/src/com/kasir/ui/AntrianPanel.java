package com.kasir.ui;

import com.kasir.model.Order;
import com.kasir.model.OrderStatus;
import com.kasir.service.PosService;
import com.kasir.util.FormatUtil;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;

public class AntrianPanel extends JPanel {
    private final PosService posService;
    private final JLabel clockLabel = new JLabel("", SwingConstants.RIGHT);
    private final JPanel preparingGrid = new JPanel(new GridLayout(0, 3, 12, 12));
    private final JPanel readyGrid = new JPanel(new GridLayout(0, 3, 12, 12));
    private final JLabel prepCount = new JLabel("0");
    private final JLabel readyCount = new JLabel("0");

    public AntrianPanel(PosService posService) {
        this.posService = posService;
        setLayout(new BorderLayout(14, 14));
        setBackground(Theme.DARK_BG);
        Theme.pad(this, 14, 18, 18, 18);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel title = new JLabel(FormatUtil.STORE_NAME + " — Status Antrean Pelanggan");
        title.setFont(new Font("SansSerif", Font.BOLD, 22));
        title.setForeground(Theme.DARK_TEXT);

        clockLabel.setFont(new Font("SansSerif", Font.BOLD, 20));
        clockLabel.setForeground(new Color(0xFC, 0xD3, 0x4D));
        JButton refreshBtn = Theme.darkButton("Refresh");
        refreshBtn.addActionListener(e -> refreshData());

        JPanel rightTop = new JPanel(new BorderLayout(10, 0));
        rightTop.setOpaque(false);
        rightTop.add(clockLabel, BorderLayout.CENTER);
        rightTop.add(refreshBtn, BorderLayout.EAST);

        top.add(title, BorderLayout.WEST);
        top.add(rightTop, BorderLayout.EAST);

        JPanel cols = new JPanel(new GridLayout(1, 2, 18, 0));
        cols.setOpaque(false);
        cols.add(buildColumn("Sedang Diproses", prepCount, preparingGrid, Theme.AMBER_GLOW, Theme.DARK_CARD));
        cols.add(buildColumn("Siap Diambil", readyCount, readyGrid, Theme.EMERALD_BRIGHT, new Color(0x06, 0x26, 0x1D)));

        add(top, BorderLayout.NORTH);
        add(cols, BorderLayout.CENTER);

        updateClock();
        new Timer(1000, e -> updateClock()).start();
        refreshData();
    }

    private JPanel buildColumn(String title, JLabel countLbl, JPanel grid, Color accent, Color bg) {
        JPanel box = new JPanel(new BorderLayout(0, 14));
        box.setBackground(bg);
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(accent, 2, true),
                BorderFactory.createEmptyBorder(16, 18, 18, 18)
        ));

        JPanel hdr = new JPanel(new BorderLayout());
        hdr.setOpaque(false);
        JLabel t = new JLabel(title);
        t.setFont(new Font("SansSerif", Font.BOLD, 24));
        t.setForeground(accent);
        countLbl.setFont(new Font("SansSerif", Font.BOLD, 24));
        countLbl.setForeground(accent);
        hdr.add(t, BorderLayout.WEST);
        hdr.add(countLbl, BorderLayout.EAST);

        grid.setOpaque(false);
        JPanel gridWrap = new JPanel(new BorderLayout());
        gridWrap.setOpaque(false);
        gridWrap.add(grid, BorderLayout.NORTH);
        box.add(hdr, BorderLayout.NORTH);
        box.add(gridWrap, BorderLayout.CENTER);
        return box;
    }

    private void updateClock() {
        clockLabel.setText(FormatUtil.formatWibClock(Instant.now()));
    }

    public void refreshData() {
        try {
            List<Order> preparing = posService.getTodayOrdersByStatus(OrderStatus.PREPARING, true);
            List<Order> ready = posService.getTodayOrdersByStatus(OrderStatus.READY, true);
            fillGrid(preparingGrid, prepCount, preparing, false);
            fillGrid(readyGrid, readyCount, ready, true);
        } catch (SQLException ex) {
            System.err.println("Gagal memuat layar antrean: " + ex.getMessage());
        }
    }

    private void fillGrid(JPanel grid, JLabel countLbl, List<Order> orders, boolean isReady) {
        grid.removeAll();
        countLbl.setText(String.valueOf(orders.size()));
        if (orders.isEmpty()) {
            JLabel empty = new JLabel(isReady ? "Menunggu pesanan siap" : "Tidak ada antrean", SwingConstants.CENTER);
            empty.setFont(Theme.FONT_HEADING);
            empty.setForeground(Theme.DARK_MUTED);
            grid.add(empty);
        } else {
            for (Order o : orders) {
                grid.add(new QueueBadgePanel(o.getQueueNumber(), isReady));
            }
        }
        grid.revalidate();
        grid.repaint();
    }
}

package com.kasir.ui;

import com.kasir.model.Order;
import com.kasir.model.OrderItem;
import com.kasir.model.OrderStatus;
import com.kasir.report.ReportGenerator;
import com.kasir.report.ReportGenerator.RevenueSummary;
import com.kasir.report.ReportGenerator.TopMenuStat;
import com.kasir.service.PosService;
import com.kasir.util.FormatUtil;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

public class RekapPanel extends JPanel {
    private final PosService posService;
    private final JComboBox<String> periodCombo = new JComboBox<>(
            new String[]{"Hari Ini", "7 Hari Terakhir", "Bulan Ini"});
    private final JLabel kpiOmzet = new JLabel("Rp 0");
    private final JLabel kpiCount = new JLabel("0");
    private final JLabel kpiTunai = new JLabel("Rp 0");
    private final JLabel kpiQris = new JLabel("Rp 0");

    private final RevenueChartPanel chartPanel = new RevenueChartPanel();
    private final DefaultTableModel topModel = new DefaultTableModel(
            new Object[]{"Menu", "Qty", "Omzet"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final DefaultTableModel histModel = new DefaultTableModel(
            new Object[]{"Antrean", "Waktu WIB", "Bayar", "Total", "Status", "Item"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable histTable = new JTable(histModel);
    private final List<Order> currentOrders = new ArrayList<>();

    public RekapPanel(PosService posService) {
        this.posService = posService;
        setLayout(new BorderLayout(12, 12));
        setBackground(Theme.BG_WARM);
        Theme.pad(this, 12, 14, 14, 14);

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filters.setOpaque(false);
        JLabel pLbl = new JLabel("Periode (WIB):");
        pLbl.setFont(Theme.FONT_BOLD);
        periodCombo.setFont(Theme.FONT_BODY);
        periodCombo.addActionListener(e -> refreshData());
        JButton refreshBtn = Theme.outlineButton("Refresh");
        refreshBtn.addActionListener(e -> refreshData());
        filters.add(pLbl);
        filters.add(periodCombo);
        filters.add(refreshBtn);

        JButton exportBtn = Theme.primaryButton("Ekspor Laporan (CSV & HTML)");
        exportBtn.addActionListener(e -> onExport());
        top.add(filters, BorderLayout.WEST);
        top.add(exportBtn, BorderLayout.EAST);

        JPanel kpis = new JPanel(new GridLayout(1, 4, 12, 0));
        kpis.setOpaque(false);
        kpis.add(buildKpiCard("TOTAL OMZET (NON-VOID)", kpiOmzet, Theme.PRIMARY));
        kpis.add(buildKpiCard("JUMLAH TRANSAKSI", kpiCount, Theme.TEXT_DARK));
        kpis.add(buildKpiCard("TOTAL TUNAI", kpiTunai, Theme.EMERALD));
        kpis.add(buildKpiCard("TOTAL QRIS", kpiQris, Theme.TEXT_DARK));

        JPanel northWrap = new JPanel(new BorderLayout(0, 10));
        northWrap.setOpaque(false);
        northWrap.add(top, BorderLayout.NORTH);
        northWrap.add(kpis, BorderLayout.CENTER);

        // Middle: Java 2D chart + Top Menu table
        JTable topTable = new JTable(topModel);
        Theme.styleTable(topTable);
        JPanel topBox = new JPanel(new BorderLayout(0, 6));
        topBox.setBackground(Theme.CARD);
        topBox.setBorder(Theme.cardBorder());
        JLabel topLbl = new JLabel("Menu Terlaris");
        topLbl.setFont(Theme.FONT_HEADING);
        topBox.add(topLbl, BorderLayout.NORTH);
        topBox.add(new JScrollPane(topTable), BorderLayout.CENTER);

        JSplitPane midSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, chartPanel, topBox);
        midSplit.setResizeWeight(0.64);
        midSplit.setBorder(null);
        midSplit.setOpaque(false);

        // Bottom: History table + Void button
        JPanel histBox = new JPanel(new BorderLayout(0, 6));
        histBox.setBackground(Theme.CARD);
        histBox.setBorder(Theme.cardBorder());
        JPanel histHdr = new JPanel(new BorderLayout());
        histHdr.setOpaque(false);
        JLabel hLbl = new JLabel("Riwayat Transaksi");
        hLbl.setFont(Theme.FONT_HEADING);
        JButton voidBtn = Theme.dangerButton("Void / Batalkan Terpilih");
        voidBtn.addActionListener(e -> onVoidSelected());
        histHdr.add(hLbl, BorderLayout.WEST);
        histHdr.add(voidBtn, BorderLayout.EAST);

        Theme.styleTable(histTable);
        histTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        histBox.add(histHdr, BorderLayout.NORTH);
        histBox.add(new JScrollPane(histTable), BorderLayout.CENTER);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, midSplit, histBox);
        mainSplit.setResizeWeight(0.48);
        mainSplit.setBorder(null);
        mainSplit.setOpaque(false);

        add(northWrap, BorderLayout.NORTH);
        add(mainSplit, BorderLayout.CENTER);
        refreshData();
    }

    private JPanel buildKpiCard(String label, JLabel valueLbl, java.awt.Color color) {
        JPanel card = new JPanel(new GridLayout(2, 1, 0, 4));
        card.setBackground(Theme.CARD);
        card.setBorder(Theme.cardBorder());
        JLabel l = new JLabel(label);
        l.setFont(new Font("SansSerif", Font.BOLD, 11));
        l.setForeground(Theme.TEXT_MUTED);
        valueLbl.setFont(new Font("SansSerif", Font.BOLD, 20));
        valueLbl.setForeground(color);
        card.add(l);
        card.add(valueLbl);
        return card;
    }

    private String periodCode() {
        int idx = periodCombo.getSelectedIndex();
        if (idx == 1) return "7d";
        if (idx == 2) return "month";
        return "today";
    }

    public void refreshData() {
        try {
            currentOrders.clear();
            currentOrders.addAll(posService.getOrdersByPeriod(periodCode()));
            RevenueSummary summary = ReportGenerator.summarize(currentOrders);

            kpiOmzet.setText(FormatUtil.formatRupiah(summary.totalOmzet()));
            kpiCount.setText(String.valueOf(summary.transactionCount()));
            kpiTunai.setText(FormatUtil.formatRupiah(summary.totalTunai()));
            kpiQris.setText(FormatUtil.formatRupiah(summary.totalQris()));
            chartPanel.setSummary(summary);

            topModel.setRowCount(0);
            for (TopMenuStat stat : summary.topMenus()) {
                topModel.addRow(new Object[]{stat.name(), stat.qty() + "x", FormatUtil.formatRupiah(stat.revenue())});
            }

            histModel.setRowCount(0);
            for (Order o : currentOrders) {
                StringBuilder itemText = new StringBuilder();
                for (OrderItem item : o.getItems()) {
                    if (!itemText.isEmpty()) itemText.append(", ");
                    itemText.append(item.getQty()).append("x ").append(item.getName());
                    if (!item.getNote().isEmpty()) itemText.append(" (").append(item.getNote()).append(")");
                }
                histModel.addRow(new Object[]{
                        o.getQueueNumber(),
                        FormatUtil.formatWibDateTime(o.getCreatedAt()),
                        o.getPaymentMethod().name(),
                        FormatUtil.formatRupiah(o.getTotalPrice()),
                        o.getStatus().getLabel(),
                        itemText.toString()
                });
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Gagal memuat rekap: " + ex.getMessage());
        }
    }

    private void onVoidSelected() {
        int row = histTable.getSelectedRow();
        if (row < 0 || row >= currentOrders.size()) {
            JOptionPane.showMessageDialog(this, "Pilih transaksi pada tabel Riwayat terlebih dahulu.");
            return;
        }
        Order target = currentOrders.get(row);
        if (target.getStatus() == OrderStatus.VOID) {
            JOptionPane.showMessageDialog(this, "Transaksi ini sudah berstatus VOID.");
            return;
        }
        int ans = JOptionPane.showConfirmDialog(
                this,
                "Batalkan transaksi " + target.getQueueNumber() + " (" + FormatUtil.formatRupiah(target.getTotalPrice()) + ")?\nStatus akan menjadi VOID dan tidak dihitung dalam omzet.",
                "Konfirmasi Void Transaksi",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (ans != JOptionPane.YES_OPTION) return;
        try {
            posService.voidOrder(target);
            refreshData();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Gagal void transaksi: " + ex.getMessage());
        }
    }

    private void onExport() {
        String label = String.valueOf(periodCombo.getSelectedItem());
        try {
            Path dir = Path.of("reports");
            Path csv = ReportGenerator.exportCsv(currentOrders, label, dir);
            Path html = ReportGenerator.exportHtml(currentOrders, label, dir);
            JOptionPane.showMessageDialog(
                    this,
                    "Laporan berhasil diekspor:\n- " + csv.toAbsolutePath() + "\n- " + html.toAbsolutePath(),
                    "Ekspor Laporan Berhasil",
                    JOptionPane.INFORMATION_MESSAGE
            );
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Gagal mengekspor laporan: " + ex.getMessage());
        }
    }
}

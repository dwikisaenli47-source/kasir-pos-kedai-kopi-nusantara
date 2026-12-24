package com.kasir.report;

import com.kasir.model.Order;
import com.kasir.model.OrderItem;
import com.kasir.model.OrderStatus;
import com.kasir.model.PaymentMethod;
import com.kasir.util.FileLogger;
import com.kasir.util.FormatUtil;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ReportGenerator {
    private ReportGenerator() {
    }

    public record TopMenuStat(String name, int qty, int revenue) {
    }

    public record RevenueSummary(
            int totalOmzet,
            int transactionCount,
            int totalTunai,
            int totalQris,
            List<TopMenuStat> topMenus
    ) {
    }

    public static RevenueSummary summarize(List<Order> orders) {
        int totalOmzet = 0;
        int txCount = 0;
        int totalTunai = 0;
        int totalQris = 0;
        Map<String, int[]> menuMap = new LinkedHashMap<>();

        for (Order order : orders) {
            if (order.getStatus() == OrderStatus.VOID) continue;
            txCount++;
            totalOmzet += order.getTotalPrice();
            if (order.getPaymentMethod() == PaymentMethod.TUNAI) {
                totalTunai += order.getTotalPrice();
            } else {
                totalQris += order.getTotalPrice();
            }

            for (OrderItem item : order.getItems()) {
                int[] acc = menuMap.computeIfAbsent(item.getName(), k -> new int[]{0, 0});
                acc[0] += item.getQty();
                acc[1] += item.calculateSubtotal();
            }
        }

        List<TopMenuStat> top = new ArrayList<>();
        for (Map.Entry<String, int[]> e : menuMap.entrySet()) {
            top.add(new TopMenuStat(e.getKey(), e.getValue()[0], e.getValue()[1]));
        }
        top.sort(Comparator.comparingInt(TopMenuStat::qty).reversed()
                .thenComparing(Comparator.comparingInt(TopMenuStat::revenue).reversed()));

        return new RevenueSummary(totalOmzet, txCount, totalTunai, totalQris, top);
    }

    public static String buildReceiptText(Order order) {
        StringBuilder sb = new StringBuilder();
        sb.append(FormatUtil.STORE_NAME).append('\n');
        sb.append("No. Antrean : ").append(order.getQueueNumber()).append('\n');
        sb.append("Waktu       : ").append(FormatUtil.formatWibDateTime(order.getCreatedAt())).append('\n');
        sb.append("--------------------------------\n");
        for (OrderItem item : order.getItems()) {
            sb.append(item.toReceiptLine()).append('\n');
        }
        sb.append("--------------------------------\n");
        sb.append("Metode Bayar: ").append(order.getPaymentMethod().name()).append('\n');
        sb.append("Total       : ").append(FormatUtil.formatRupiah(order.getTotalPrice())).append('\n');
        if (order.getPaymentMethod() == PaymentMethod.TUNAI && order.getCashReceived() != null) {
            sb.append("Tunai       : ").append(FormatUtil.formatRupiah(order.getCashReceived())).append('\n');
            sb.append("Kembalian   : ").append(FormatUtil.formatRupiah(
                    order.getChangeAmount() == null ? 0 : order.getChangeAmount())).append('\n');
        }
        sb.append("Terima kasih atas pesanan Anda!\n");
        return sb.toString();
    }

    public static Path exportReceiptTxt(Order order, Path outDir) throws IOException {
        Files.createDirectories(outDir);
        String filename = "struk-" + order.getQueueNumber() + "-" + FormatUtil.todayWib() + ".txt";
        Path file = outDir.resolve(filename);
        Files.writeString(file, buildReceiptText(order), StandardCharsets.UTF_8);
        FileLogger.log("REPORT", "Struk diekspor ke " + file);
        return file;
    }

    public static Path exportCsv(List<Order> orders, String periodLabel, Path outDir) throws IOException {
        Files.createDirectories(outDir);
        Path file = outDir.resolve("laporan-penjualan-" + FormatUtil.todayWib() + ".csv");
        StringBuilder sb = new StringBuilder();
        sb.append("No Antrean,Waktu WIB,Metode Bayar,Total,Status,Rincian Item\n");
        for (Order o : orders) {
            StringBuilder itemsText = new StringBuilder();
            for (OrderItem item : o.getItems()) {
                if (!itemsText.isEmpty()) itemsText.append("; ");
                itemsText.append(item.getQty()).append("x ").append(item.getName());
                if (!item.getNote().isEmpty()) {
                    itemsText.append(" (").append(item.getNote()).append(')');
                }
            }
            sb.append(csv(o.getQueueNumber())).append(',')
              .append(csv(FormatUtil.formatWibDateTime(o.getCreatedAt()))).append(',')
              .append(csv(o.getPaymentMethod().name())).append(',')
              .append(o.getTotalPrice()).append(',')
              .append(csv(o.getStatus().name())).append(',')
              .append(csv(itemsText.toString())).append('\n');
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
        FileLogger.log("REPORT", "Laporan CSV (" + periodLabel + ") diekspor ke " + file);
        return file;
    }

    public static Path exportHtml(List<Order> orders, String periodLabel, Path outDir) throws IOException {
        Files.createDirectories(outDir);
        RevenueSummary summary = summarize(orders);
        Path file = outDir.resolve("laporan-penjualan-" + FormatUtil.todayWib() + ".html");
        StringBuilder rows = new StringBuilder();
        for (TopMenuStat stat : summary.topMenus()) {
            rows.append("<tr><td>").append(esc(stat.name()))
                .append("</td><td style='text-align:right'>").append(stat.qty()).append("x</td>")
                .append("<td style='text-align:right'>").append(FormatUtil.formatRupiah(stat.revenue()))
                .append("</td></tr>");
        }
        String html = """
                <!doctype html>
                <html lang="id"><head><meta charset="utf-8"><title>Laporan Penjualan - %s</title>
                <style>
                  body{font-family:'Times New Roman',serif;max-width:780px;margin:28px auto;color:#1c1917}
                  h1{color:#1e3a5f;margin-bottom:4px}.meta{color:#57534e;margin-bottom:18px}
                  .grid{display:grid;grid-template-columns:repeat(4,1fr);gap:10px;margin-bottom:20px}
                  .card{border:1px solid #cbd5e1;padding:10px;border-radius:8px;background:#f8fafc}
                  table{width:100%%;border-collapse:collapse}th,td{border:1px solid #cbd5e1;padding:8px}
                  th{background:#1e3a5f;color:#fff;text-align:left}
                </style></head><body>
                <h1>%s</h1>
                <div class="meta">Periode: %s | Diekspor: %s</div>
                <div class="grid">
                  <div class="card"><small>Total Omzet</small><div><strong>%s</strong></div></div>
                  <div class="card"><small>Transaksi Valid</small><div><strong>%d</strong></div></div>
                  <div class="card"><small>Total Tunai</small><div><strong>%s</strong></div></div>
                  <div class="card"><small>Total QRIS</small><div><strong>%s</strong></div></div>
                </div>
                <h2>Menu Terlaris</h2>
                <table><thead><tr><th>Menu</th><th>Qty</th><th>Omzet</th></tr></thead><tbody>%s</tbody></table>
                </body></html>
                """.formatted(
                esc(FormatUtil.STORE_NAME),
                esc(FormatUtil.STORE_NAME + " — Laporan Penjualan"),
                esc(periodLabel),
                esc(FormatUtil.formatWibDateTime(java.time.Instant.now())),
                esc(FormatUtil.formatRupiah(summary.totalOmzet())),
                summary.transactionCount(),
                esc(FormatUtil.formatRupiah(summary.totalTunai())),
                esc(FormatUtil.formatRupiah(summary.totalQris())),
                rows.isEmpty() ? "<tr><td colspan='3'>Belum ada penjualan</td></tr>" : rows.toString()
        );
        Files.writeString(file, html, StandardCharsets.UTF_8);
        FileLogger.log("REPORT", "Laporan HTML (" + periodLabel + ") diekspor ke " + file);
        return file;
    }

    private static String csv(String s) {
        String safe = (s == null) ? "" : s.replace("\"", "\"\"");
        return "\"" + safe + "\"";
    }

    private static String esc(String s) {
        return (s == null) ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}

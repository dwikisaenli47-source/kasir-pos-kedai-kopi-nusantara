package com.kasir.ui;

import com.kasir.model.Order;
import com.kasir.model.OrderItem;
import com.kasir.model.OrderStatus;
import com.kasir.model.PaymentMethod;
import com.kasir.model.Product;
import com.kasir.report.ReportGenerator;
import com.kasir.service.PosService;
import com.kasir.util.FormatUtil;
import com.kasir.util.InsufficientCashException;
import com.kasir.util.OrderCalculator;
import com.kasir.util.PosValidationException;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;

public class KasirPanel extends JPanel {
    private final PosService posService;
    private final List<Product> allProducts = new ArrayList<>();
    private final List<Product> filteredProducts = new ArrayList<>();
    private final List<OrderItem> cart = new ArrayList<>();
    private final List<Order> readyOrders = new ArrayList<>();

    private final JComboBox<String> categoryCombo = new JComboBox<>(new String[]{"Semua"});
    private final JTextField searchField = new JTextField(14);
    private final DefaultTableModel menuModel = new DefaultTableModel(
            new Object[]{"Menu", "Kategori", "Harga", "Status"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable menuTable = new JTable(menuModel);

    private final DefaultTableModel cartModel = new DefaultTableModel(
            new Object[]{"Menu", "Qty", "Catatan", "Subtotal"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable cartTable = new JTable(cartModel);

    private final JLabel totalLabel = new JLabel("Rp 0", SwingConstants.RIGHT);
    private final JLabel changeLabel = new JLabel("Rp 0", SwingConstants.RIGHT);
    private final JRadioButton tunaiRadio = new JRadioButton("Tunai", true);
    private final JRadioButton qrisRadio = new JRadioButton("QRIS");
    private final JTextField cashField = new JTextField(10);
    private final JPanel readyStrip = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
    private final JLabel readyTitle = new JLabel("Pesanan Siap Diambil (0)");

    public KasirPanel(PosService posService) {
        this.posService = posService;
        setLayout(new BorderLayout(12, 12));
        setBackground(Theme.BG_WARM);
        Theme.pad(this, 12, 14, 14, 14);

        add(buildReadyPanel(), BorderLayout.NORTH);
        add(buildMainSplit(), BorderLayout.CENTER);
        refreshData();
    }

    private JPanel buildReadyPanel() {
        JPanel box = new JPanel(new BorderLayout(8, 6));
        box.setBackground(Theme.EMERALD_SOFT);
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.EMERALD_BRIGHT, 1, true),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)
        ));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        readyTitle.setFont(Theme.FONT_BOLD);
        readyTitle.setForeground(Theme.EMERALD);
        JButton resetBtn = Theme.outlineButton("Reset Antrean ke A-01");
        resetBtn.addActionListener(e -> onResetQueue());
        top.add(readyTitle, BorderLayout.WEST);
        top.add(resetBtn, BorderLayout.EAST);

        readyStrip.setOpaque(false);
        box.add(top, BorderLayout.NORTH);
        box.add(readyStrip, BorderLayout.CENTER);
        return box;
    }

    private JSplitPane buildMainSplit() {
        // Left: menu catalog
        JPanel left = new JPanel(new BorderLayout(0, 10));
        left.setBackground(Theme.CARD);
        left.setBorder(Theme.cardBorder());

        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filterBar.setOpaque(false);
        JLabel catLbl = new JLabel("Kategori:");
        catLbl.setFont(Theme.FONT_BOLD);
        categoryCombo.setFont(Theme.FONT_BODY);
        categoryCombo.addActionListener(e -> applyMenuFilter());
        searchField.setFont(Theme.FONT_BODY);
        searchField.getDocument().addDocumentListener(SimpleDocListener.of(this::applyMenuFilter));
        JButton refreshBtn = Theme.outlineButton("Refresh");
        refreshBtn.addActionListener(e -> refreshData());

        filterBar.add(catLbl);
        filterBar.add(categoryCombo);
        filterBar.add(new JLabel("Cari:"));
        filterBar.add(searchField);
        filterBar.add(refreshBtn);

        Theme.styleTable(menuTable);
        menuTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JButton addBtn = Theme.primaryButton("+ Tambah ke Keranjang");
        addBtn.addActionListener(e -> onAddSelectedProduct());

        left.add(filterBar, BorderLayout.NORTH);
        left.add(new JScrollPane(menuTable), BorderLayout.CENTER);
        left.add(addBtn, BorderLayout.SOUTH);

        // Right: cart + payment
        JPanel right = new JPanel(new BorderLayout(0, 10));
        right.setBackground(Theme.CARD);
        right.setBorder(Theme.cardBorder());

        JLabel cartHdr = new JLabel("Keranjang Pesanan");
        cartHdr.setFont(Theme.FONT_HEADING);
        cartHdr.setForeground(Theme.TEXT_DARK);

        Theme.styleTable(cartTable);
        cartTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JPanel cartActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        cartActions.setOpaque(false);
        JButton plusBtn = Theme.outlineButton("+1");
        plusBtn.addActionListener(e -> adjustSelectedCart(1));
        JButton minusBtn = Theme.outlineButton("-1");
        minusBtn.addActionListener(e -> adjustSelectedCart(-1));
        JButton noteBtn = Theme.outlineButton("Catatan");
        noteBtn.addActionListener(e -> editSelectedNote());
        JButton clearBtn = Theme.outlineButton("Kosongkan");
        clearBtn.addActionListener(e -> {
            cart.clear();
            renderCart();
        });
        cartActions.add(plusBtn);
        cartActions.add(minusBtn);
        cartActions.add(noteBtn);
        cartActions.add(clearBtn);

        JPanel cartCenter = new JPanel(new BorderLayout(0, 6));
        cartCenter.setOpaque(false);
        cartCenter.add(new JScrollPane(cartTable), BorderLayout.CENTER);
        cartCenter.add(cartActions, BorderLayout.SOUTH);

        JPanel payBox = new JPanel(new GridLayout(0, 1, 6, 6));
        payBox.setBackground(Theme.AMBER_SOFT);
        payBox.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JPanel totalRow = new JPanel(new BorderLayout());
        totalRow.setOpaque(false);
        JLabel tLbl = new JLabel("Total Tagihan (Rekursif):");
        tLbl.setFont(Theme.FONT_BOLD);
        totalLabel.setFont(new Font("SansSerif", Font.BOLD, 18));
        totalLabel.setForeground(Theme.PRIMARY_DARK);
        totalRow.add(tLbl, BorderLayout.WEST);
        totalRow.add(totalLabel, BorderLayout.EAST);

        ButtonGroup bg = new ButtonGroup();
        bg.add(tunaiRadio);
        bg.add(qrisRadio);
        tunaiRadio.setOpaque(false);
        qrisRadio.setOpaque(false);
        tunaiRadio.setFont(Theme.FONT_BOLD);
        qrisRadio.setFont(Theme.FONT_BOLD);
        tunaiRadio.addActionListener(e -> updatePaymentState());
        qrisRadio.addActionListener(e -> updatePaymentState());

        JPanel methodRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        methodRow.setOpaque(false);
        methodRow.add(new JLabel("Bayar:"));
        methodRow.add(tunaiRadio);
        methodRow.add(qrisRadio);

        JPanel cashRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        cashRow.setOpaque(false);
        cashRow.add(new JLabel("Tunai:"));
        cashField.setFont(Theme.FONT_BOLD);
        cashField.getDocument().addDocumentListener(SimpleDocListener.of(this::updatePaymentState));
        JButton exactBtn = Theme.outlineButton("Pas");
        exactBtn.addActionListener(e -> cashField.setText(String.valueOf(getCartTotal())));
        JButton fiftyBtn = Theme.outlineButton("50rb");
        fiftyBtn.addActionListener(e -> cashField.setText("50000"));
        JButton hundredBtn = Theme.outlineButton("100rb");
        hundredBtn.addActionListener(e -> cashField.setText("100000"));
        cashRow.add(cashField);
        cashRow.add(exactBtn);
        cashRow.add(fiftyBtn);
        cashRow.add(hundredBtn);

        JPanel changeRow = new JPanel(new BorderLayout());
        changeRow.setOpaque(false);
        changeRow.add(new JLabel("Kembalian:"), BorderLayout.WEST);
        changeLabel.setFont(Theme.FONT_BOLD);
        changeLabel.setForeground(Theme.EMERALD);
        changeRow.add(changeLabel, BorderLayout.EAST);

        JButton payBtn = Theme.primaryButton("Bayar & Proses");
        payBtn.setPreferredSize(new Dimension(200, 40));
        payBtn.addActionListener(e -> onCheckout());

        payBox.add(totalRow);
        payBox.add(methodRow);
        payBox.add(cashRow);
        payBox.add(changeRow);
        payBox.add(payBtn);

        right.add(cartHdr, BorderLayout.NORTH);
        right.add(cartCenter, BorderLayout.CENTER);
        right.add(payBox, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.54);
        split.setBorder(null);
        split.setOpaque(false);
        return split;
    }

    public void refreshData() {
        try {
            allProducts.clear();
            allProducts.addAll(posService.listProducts());

            String selectedCat = String.valueOf(categoryCombo.getSelectedItem());
            Set<String> cats = new LinkedHashSet<>();
            cats.add("Semua");
            for (Product p : allProducts) cats.add(p.getCategory());
            categoryCombo.removeAllItems();
            for (String c : cats) categoryCombo.addItem(c);
            if (cats.contains(selectedCat)) categoryCombo.setSelectedItem(selectedCat);

            applyMenuFilter();

            readyOrders.clear();
            readyOrders.addAll(posService.getTodayOrdersByStatus(OrderStatus.READY, true));
            renderReadyStrip();
        } catch (SQLException ex) {
            showError("Gagal memuat data Kasir: " + ex.getMessage());
        }
    }

    public void addItemDirect(Product product, int qty, String note) {
        if (!product.isAvailable()) return;
        for (OrderItem item : cart) {
            if (item.getProductId().equals(product.getId())) {
                item.setQty(item.getQty() + qty);
                if (note != null && !note.isBlank()) item.setNote(note);
                renderCart();
                return;
            }
        }
        cart.add(new OrderItem(product.getId(), product.getName(), product.getPrice(), qty, note));
        renderCart();
    }

    public void setCashInputText(String value) {
        cashField.setText(value);
        updatePaymentState();
    }

    private void applyMenuFilter() {
        String cat = categoryCombo.getSelectedItem() == null ? "Semua" : categoryCombo.getSelectedItem().toString();
        String q = searchField.getText().trim().toLowerCase();
        filteredProducts.clear();
        menuModel.setRowCount(0);
        for (Product p : allProducts) {
            boolean catOk = "Semua".equals(cat) || p.getCategory().equals(cat);
            boolean searchOk = q.isEmpty() || p.getName().toLowerCase().contains(q);
            if (catOk && searchOk) {
                filteredProducts.add(p);
                menuModel.addRow(new Object[]{
                        p.getName(), p.getCategory(), FormatUtil.formatRupiah(p.getPrice()),
                        p.isAvailable() ? "Tersedia" : "Habis"
                });
            }
        }
    }

    private void renderReadyStrip() {
        readyStrip.removeAll();
        readyTitle.setText("Pesanan Siap Diambil (" + readyOrders.size() + ")");
        if (readyOrders.isEmpty()) {
            JLabel empty = new JLabel("Belum ada pesanan berstatus Siap Diambil.");
            empty.setFont(Theme.FONT_SMALL);
            empty.setForeground(Theme.TEXT_MUTED);
            readyStrip.add(empty);
        } else {
            for (Order o : readyOrders) {
                JButton btn = Theme.emeraldButton(o.getQueueNumber() + " — Sudah Diambil");
                btn.addActionListener(e -> {
                    try {
                        posService.markCompleted(o);
                        refreshData();
                    } catch (SQLException ex) {
                        showError("Gagal menyelesaikan pesanan: " + ex.getMessage());
                    }
                });
                readyStrip.add(btn);
            }
        }
        readyStrip.revalidate();
        readyStrip.repaint();
    }

    private void onAddSelectedProduct() {
        int row = menuTable.getSelectedRow();
        if (row < 0 || row >= filteredProducts.size()) {
            showError("Pilih menu di tabel kiri terlebih dahulu.");
            return;
        }
        Product p = filteredProducts.get(row);
        if (!p.isAvailable()) {
            showError("Menu \"" + p.getName() + "\" sedang habis.");
            return;
        }
        addItemDirect(p, 1, "");
    }

    private void adjustSelectedCart(int delta) {
        int row = cartTable.getSelectedRow();
        if (row < 0 || row >= cart.size()) return;
        OrderItem item = cart.get(row);
        int next = item.getQty() + delta;
        if (next <= 0) {
            cart.remove(row);
        } else {
            item.setQty(next);
        }
        renderCart();
    }

    private void editSelectedNote() {
        int row = cartTable.getSelectedRow();
        if (row < 0 || row >= cart.size()) return;
        OrderItem item = cart.get(row);
        String note = JOptionPane.showInputDialog(this, "Catatan untuk " + item.getName() + ":", item.getNote());
        if (note != null) {
            item.setNote(note);
            renderCart();
        }
    }

    private void renderCart() {
        cartModel.setRowCount(0);
        for (OrderItem item : cart) {
            cartModel.addRow(new Object[]{
                    item.getName(),
                    item.getQty() + "x",
                    item.getNote(),
                    FormatUtil.formatRupiah(item.calculateSubtotal())
            });
        }
        updatePaymentState();
    }

    private int getCartTotal() {
        return OrderCalculator.sumSubtotalRecursive(cart, 0);
    }

    private int parseCashInput() {
        String digits = cashField.getText().replaceAll("[^0-9]", "");
        return digits.isEmpty() ? 0 : Integer.parseInt(digits);
    }

    private void updatePaymentState() {
        int total = getCartTotal();
        totalLabel.setText(FormatUtil.formatRupiah(total));
        boolean isTunai = tunaiRadio.isSelected();
        cashField.setEnabled(isTunai);
        if (!isTunai) {
            changeLabel.setText("QRIS (Pas)");
            changeLabel.setForeground(Theme.EMERALD);
            return;
        }
        int received = parseCashInput();
        int diff = received - total;
        if (diff >= 0) {
            changeLabel.setText(FormatUtil.formatRupiah(diff));
            changeLabel.setForeground(Theme.EMERALD);
        } else {
            changeLabel.setText("Kurang " + FormatUtil.formatRupiah(-diff));
            changeLabel.setForeground(Theme.DANGER);
        }
    }

    private void onCheckout() {
        try {
            PaymentMethod method = qrisRadio.isSelected() ? PaymentMethod.QRIS : PaymentMethod.TUNAI;
            int cash = method == PaymentMethod.TUNAI ? parseCashInput() : 0;
            Order order = posService.checkout(new ArrayList<>(cart), method, cash);

            String receipt = ReportGenerator.buildReceiptText(order);
            JTextArea area = new JTextArea(receipt, 14, 34);
            area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
            area.setEditable(false);

            Object[] options = {"Simpan Struk (.txt)", "Pesanan Baru"};
            int pick = JOptionPane.showOptionDialog(
                    this,
                    new JScrollPane(area),
                    "Struk Digital — Antrean " + order.getQueueNumber(),
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null, options, options[1]
            );
            if (pick == 0) {
                Path saved = ReportGenerator.exportReceiptTxt(order, Path.of("reports"));
                JOptionPane.showMessageDialog(this, "Struk disimpan ke:\n" + saved.toAbsolutePath());
            }

            cart.clear();
            cashField.setText("");
            tunaiRadio.setSelected(true);
            renderCart();
            refreshData();
        } catch (PosValidationException | InsufficientCashException ex) {
            showError(ex.getMessage());
        } catch (Exception ex) {
            showError("Gagal memproses transaksi: " + ex.getMessage());
        }
    }

    private void onResetQueue() {
        int ans = JOptionPane.showConfirmDialog(
                this,
                "Yakin reset nomor antrean ke A-01?",
                "Konfirmasi Reset Antrean",
                JOptionPane.YES_NO_OPTION
        );
        if (ans != JOptionPane.YES_OPTION) return;
        try {
            posService.resetQueue();
            JOptionPane.showMessageDialog(this, "Nomor antrean direset ke A-01 untuk pesanan berikutnya.");
        } catch (SQLException ex) {
            showError("Gagal mereset antrean: " + ex.getMessage());
        }
    }

    private void showError(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Perhatian", JOptionPane.WARNING_MESSAGE);
    }
}

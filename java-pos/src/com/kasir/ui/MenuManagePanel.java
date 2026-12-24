package com.kasir.ui;

import com.kasir.model.Product;
import com.kasir.service.PosService;
import com.kasir.util.FormatUtil;
import com.kasir.util.PosValidationException;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

public class MenuManagePanel extends JPanel {
    private final PosService posService;
    private final List<Product> products = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"Nama Menu", "Kategori", "Harga", "Status"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    private final JTextField nameField = new JTextField(18);
    private final JTextField priceField = new JTextField(10);
    private final JTextField categoryField = new JTextField("Minuman", 14);
    private String editingId;

    public MenuManagePanel(PosService posService) {
        this.posService = posService;
        setLayout(new BorderLayout(14, 12));
        setBackground(Theme.BG_WARM);
        Theme.pad(this, 12, 14, 14, 14);

        add(buildFormPanel(), BorderLayout.WEST);
        add(buildTablePanel(), BorderLayout.CENTER);
        refreshData();
    }

    private JPanel buildFormPanel() {
        JPanel box = new JPanel(new BorderLayout(0, 12));
        box.setBackground(Theme.CARD);
        box.setBorder(Theme.cardBorder());

        JLabel title = new JLabel("Tambah / Edit Menu");
        title.setFont(Theme.FONT_HEADING);

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 4, 6, 4);
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.WEST;

        gc.gridx = 0; gc.gridy = 0;
        fields.add(new JLabel("Nama Menu"), gc);
        gc.gridy = 1;
        nameField.setFont(Theme.FONT_BODY);
        fields.add(nameField, gc);

        gc.gridy = 2;
        fields.add(new JLabel("Harga (Rp)"), gc);
        gc.gridy = 3;
        priceField.setFont(Theme.FONT_BODY);
        fields.add(priceField, gc);

        gc.gridy = 4;
        fields.add(new JLabel("Kategori"), gc);
        gc.gridy = 5;
        categoryField.setFont(Theme.FONT_BODY);
        fields.add(categoryField, gc);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        btns.setOpaque(false);
        JButton saveBtn = Theme.primaryButton("Simpan Menu");
        saveBtn.addActionListener(e -> onSave());
        JButton clearBtn = Theme.outlineButton("Batal");
        clearBtn.addActionListener(e -> resetForm());
        btns.add(saveBtn);
        btns.add(clearBtn);

        box.add(title, BorderLayout.NORTH);
        box.add(fields, BorderLayout.CENTER);
        box.add(btns, BorderLayout.SOUTH);
        return box;
    }

    private JPanel buildTablePanel() {
        JPanel box = new JPanel(new BorderLayout(0, 8));
        box.setBackground(Theme.CARD);
        box.setBorder(Theme.cardBorder());

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel hdr = new JLabel("Daftar Menu Toko");
        hdr.setFont(Theme.FONT_HEADING);
        JPanel acts = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        acts.setOpaque(false);
        JButton editBtn = Theme.outlineButton("Edit Terpilih");
        editBtn.addActionListener(e -> onEditSelected());
        JButton toggleBtn = Theme.emeraldButton("Toggle Tersedia/Habis");
        toggleBtn.addActionListener(e -> onToggleSelected());
        JButton delBtn = Theme.dangerButton("Hapus");
        delBtn.addActionListener(e -> onDeleteSelected());
        acts.add(editBtn);
        acts.add(toggleBtn);
        acts.add(delBtn);

        top.add(hdr, BorderLayout.WEST);
        top.add(acts, BorderLayout.EAST);

        Theme.styleTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        box.add(top, BorderLayout.NORTH);
        box.add(new JScrollPane(table), BorderLayout.CENTER);
        return box;
    }

    public void refreshData() {
        try {
            products.clear();
            products.addAll(posService.listProducts());
            model.setRowCount(0);
            for (Product p : products) {
                model.addRow(new Object[]{
                        p.getName(), p.getCategory(), FormatUtil.formatRupiah(p.getPrice()),
                        p.isAvailable() ? "Tersedia" : "Habis"
                });
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Gagal memuat menu: " + ex.getMessage());
        }
    }

    private void onSave() {
        int price;
        try {
            price = Integer.parseInt(priceField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Harga harus berupa angka bulat.");
            return;
        }
        try {
            posService.saveProduct(editingId, nameField.getText(), price, categoryField.getText());
            resetForm();
            refreshData();
        } catch (PosValidationException | SQLException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage());
        }
    }

    private void onEditSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= products.size()) return;
        Product p = products.get(row);
        editingId = p.getId();
        nameField.setText(p.getName());
        priceField.setText(String.valueOf(p.getPrice()));
        categoryField.setText(p.getCategory());
    }

    private void onToggleSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= products.size()) return;
        Product p = products.get(row);
        try {
            posService.toggleProductAvailability(p.getId(), !p.isAvailable());
            refreshData();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Gagal mengubah status menu: " + ex.getMessage());
        }
    }

    private void onDeleteSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= products.size()) return;
        Product p = products.get(row);
        int ans = JOptionPane.showConfirmDialog(
                this,
                "Hapus menu \"" + p.getName() + "\"?",
                "Konfirmasi Hapus Menu",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (ans != JOptionPane.YES_OPTION) return;
        try {
            posService.deleteProduct(p.getId(), p.getName());
            if (p.getId().equals(editingId)) resetForm();
            refreshData();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Gagal menghapus menu: " + ex.getMessage());
        }
    }

    private void resetForm() {
        editingId = null;
        nameField.setText("");
        priceField.setText("");
        categoryField.setText("Minuman");
    }
}

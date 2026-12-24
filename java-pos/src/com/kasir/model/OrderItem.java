package com.kasir.model;

import com.kasir.util.FormatUtil;

public class OrderItem implements Payable {
    private String productId;
    private String name;
    private int price;
    private int qty;
    private String note;

    public OrderItem(String productId, String name, int price, int qty, String note) {
        this.productId = productId;
        this.name = name;
        this.price = price;
        this.qty = qty;
        this.note = (note == null) ? "" : note.trim();
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getPrice() {
        return price;
    }

    public void setPrice(int price) {
        this.price = price;
    }

    public int getQty() {
        return qty;
    }

    public void setQty(int qty) {
        this.qty = qty;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = (note == null) ? "" : note.trim();
    }

    @Override
    public int calculateSubtotal() {
        return price * qty;
    }

    @Override
    public String toReceiptLine() {
        String base = qty + "x " + name + " — " + FormatUtil.formatRupiah(calculateSubtotal());
        if (!note.isEmpty()) {
            return base + System.lineSeparator() + "   Catatan: " + note;
        }
        return base;
    }
}

package com.kasir.model;

import com.kasir.util.FormatUtil;
import java.time.Instant;

public class Product extends BaseEntity {
    private String name;
    private int price;
    private String category;
    private boolean available;

    public Product(String id, String name, int price, String category, boolean available, Instant createdAt) {
        super(id, createdAt);
        this.name = name;
        this.price = price;
        this.category = (category == null || category.isBlank()) ? "Umum" : category.trim();
        this.available = available;
    }

    public Product(String name, int price, String category) {
        this(null, name, price, category, true, Instant.now());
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

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = (category == null || category.isBlank()) ? "Umum" : category.trim();
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    @Override
    public String getSummary() {
        String state = available ? "Tersedia" : "Habis";
        return name + " (" + category + ") - " + FormatUtil.formatRupiah(price) + " [" + state + "]";
    }
}

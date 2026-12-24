package com.kasir.data;

import com.kasir.model.Product;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ProductDao {
    private final DatabaseManager db;

    public ProductDao() {
        this(DatabaseManager.getInstance());
    }

    public ProductDao(DatabaseManager db) {
        this.db = db;
    }

    public List<Product> findAll() throws SQLException {
        String table = db.isPostgres() ? "public.products" : "products";
        String sql = "SELECT id, name, price, category, is_available, created_at FROM " + table
                + " ORDER BY category ASC, name ASC";
        List<Product> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String id = rs.getString("id");
                String name = rs.getString("name");
                int price = rs.getInt("price");
                String category = rs.getString("category");
                boolean available = db.isPostgres()
                        ? rs.getBoolean("is_available")
                        : rs.getInt("is_available") != 0;
                Instant createdAt = readInstant(rs, "created_at");
                list.add(new Product(id, name, price, category, available, createdAt));
            }
        }
        return list;
    }

    public Product insert(Product product) throws SQLException {
        if (db.isPostgres()) {
            String sql = "INSERT INTO public.products (id, name, price, category, is_available, created_at) "
                    + "VALUES (?::uuid, ?, ?, ?, ?, ?)";
            try (Connection conn = db.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, product.getId());
                ps.setString(2, product.getName());
                ps.setInt(3, product.getPrice());
                ps.setString(4, product.getCategory());
                ps.setBoolean(5, product.isAvailable());
                ps.setTimestamp(6, Timestamp.from(product.getCreatedAt()));
                ps.executeUpdate();
            }
        } else {
            String sql = "INSERT INTO products (id, name, price, category, is_available, created_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";
            try (Connection conn = db.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, product.getId());
                ps.setString(2, product.getName());
                ps.setInt(3, product.getPrice());
                ps.setString(4, product.getCategory());
                ps.setInt(5, product.isAvailable() ? 1 : 0);
                ps.setString(6, product.getCreatedAt().toString());
                ps.executeUpdate();
            }
        }
        return product;
    }

    public void update(Product product) throws SQLException {
        String sql = db.isPostgres()
                ? "UPDATE public.products SET name = ?, price = ?, category = ? WHERE id = ?::uuid"
                : "UPDATE products SET name = ?, price = ?, category = ? WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, product.getName());
            ps.setInt(2, product.getPrice());
            ps.setString(3, product.getCategory());
            ps.setString(4, ensureUuid(product.getId()));
            ps.executeUpdate();
        }
    }

    public void setAvailable(String id, boolean available) throws SQLException {
        String sql = db.isPostgres()
                ? "UPDATE public.products SET is_available = ? WHERE id = ?::uuid"
                : "UPDATE products SET is_available = ? WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (db.isPostgres()) {
                ps.setBoolean(1, available);
            } else {
                ps.setInt(1, available ? 1 : 0);
            }
            ps.setString(2, ensureUuid(id));
            ps.executeUpdate();
        }
    }

    public void delete(String id) throws SQLException {
        String sql = db.isPostgres()
                ? "DELETE FROM public.products WHERE id = ?::uuid"
                : "DELETE FROM products WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ensureUuid(id));
            ps.executeUpdate();
        }
    }

    private Instant readInstant(ResultSet rs, String col) throws SQLException {
        if (db.isPostgres()) {
            Timestamp ts = rs.getTimestamp(col);
            return (ts == null) ? Instant.now() : ts.toInstant();
        }
        String raw = rs.getString(col);
        return (raw == null || raw.isBlank()) ? Instant.now() : Instant.parse(raw);
    }

    private String ensureUuid(String id) {
        return db.isPostgres() ? UUID.fromString(id).toString() : id;
    }
}

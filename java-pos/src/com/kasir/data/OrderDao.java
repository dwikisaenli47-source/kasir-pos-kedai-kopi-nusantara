package com.kasir.data;

import com.kasir.model.Order;
import com.kasir.model.OrderItem;
import com.kasir.model.OrderStatus;
import com.kasir.model.PaymentMethod;
import com.kasir.util.FormatUtil;
import com.kasir.util.JsonUtil;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class OrderDao {
    private final DatabaseManager db;

    public OrderDao() {
        this(DatabaseManager.getInstance());
    }

    public OrderDao(DatabaseManager db) {
        this.db = db;
    }

    public Order createOrderWithQueue(
            List<OrderItem> items,
            int totalPrice,
            PaymentMethod paymentMethod,
            Integer cashReceived,
            Integer changeAmount
    ) throws SQLException {
        LocalDate today = FormatUtil.todayWib();
        Instant now = Instant.now();
        String newId = UUID.randomUUID().toString();
        String itemsJson = JsonUtil.toItemsJson(items);

        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int currentNum = 0;
                LocalDate lastReset = today;

                if (db.isPostgres()) {
                    try (PreparedStatement ensure = conn.prepareStatement(
                            "INSERT INTO public.queue_state (id) VALUES (1) ON CONFLICT (id) DO NOTHING")) {
                        ensure.executeUpdate();
                    }
                    try (PreparedStatement lock = conn.prepareStatement(
                            "SELECT current_number, last_reset_date FROM public.queue_state WHERE id = 1 FOR UPDATE");
                         ResultSet rs = lock.executeQuery()) {
                        if (rs.next()) {
                            currentNum = rs.getInt("current_number");
                            Date d = rs.getDate("last_reset_date");
                            lastReset = (d == null) ? today : d.toLocalDate();
                        }
                    }
                } else {
                    try (PreparedStatement ensure = conn.prepareStatement(
                            "INSERT OR IGNORE INTO queue_state (id, current_number, last_reset_date) VALUES (1, 0, ?)")) {
                        ensure.setString(1, today.toString());
                        ensure.executeUpdate();
                    }
                    try (PreparedStatement sel = conn.prepareStatement(
                            "SELECT current_number, last_reset_date FROM queue_state WHERE id = 1");
                         ResultSet rs = sel.executeQuery()) {
                        if (rs.next()) {
                            currentNum = rs.getInt("current_number");
                            String rawDate = rs.getString("last_reset_date");
                            lastReset = (rawDate == null || rawDate.isBlank()) ? today : LocalDate.parse(rawDate);
                        }
                    }
                }

                int nextNum = lastReset.isBefore(today) ? 1 : currentNum + 1;
                String queueNumber = String.format("A-%02d", nextNum);

                String updateQueueSql = db.isPostgres()
                        ? "UPDATE public.queue_state SET current_number = ?, last_reset_date = ? WHERE id = 1"
                        : "UPDATE queue_state SET current_number = ?, last_reset_date = ? WHERE id = 1";
                try (PreparedStatement upd = conn.prepareStatement(updateQueueSql)) {
                    upd.setInt(1, nextNum);
                    if (db.isPostgres()) {
                        upd.setDate(2, Date.valueOf(today));
                    } else {
                        upd.setString(2, today.toString());
                    }
                    upd.executeUpdate();
                }

                String insertSql = db.isPostgres()
                        ? "INSERT INTO public.orders (id, queue_number, items, total_price, payment_method, "
                        + "cash_received, change_amount, status, created_at) "
                        + "VALUES (?::uuid, ?, ?::jsonb, ?, ?, ?, ?, 'PREPARING', ?)"
                        : "INSERT INTO orders (id, queue_number, items, total_price, payment_method, "
                        + "cash_received, change_amount, status, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, 'PREPARING', ?)";
                try (PreparedStatement ins = conn.prepareStatement(insertSql)) {
                    ins.setString(1, newId);
                    ins.setString(2, queueNumber);
                    ins.setString(3, itemsJson);
                    ins.setInt(4, totalPrice);
                    ins.setString(5, paymentMethod.name());
                    if (cashReceived == null) {
                        ins.setNull(6, Types.INTEGER);
                    } else {
                        ins.setInt(6, cashReceived);
                    }
                    if (changeAmount == null) {
                        ins.setNull(7, Types.INTEGER);
                    } else {
                        ins.setInt(7, changeAmount);
                    }
                    if (db.isPostgres()) {
                        ins.setTimestamp(8, Timestamp.from(now));
                    } else {
                        ins.setString(8, now.toString());
                    }
                    ins.executeUpdate();
                }

                conn.commit();
                return new Order(
                        newId,
                        queueNumber,
                        items,
                        totalPrice,
                        paymentMethod,
                        cashReceived,
                        changeAmount,
                        OrderStatus.PREPARING,
                        now
                );
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public List<Order> findByRange(Instant start, Instant end, boolean ascending) throws SQLException {
        String table = db.isPostgres() ? "public.orders" : "orders";
        String dir = ascending ? "ASC" : "DESC";
        String sql = "SELECT id, queue_number, items, total_price, payment_method, cash_received, change_amount, status, created_at "
                + "FROM " + table + " WHERE created_at >= ? AND created_at <= ? ORDER BY created_at " + dir;
        List<Order> result = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bindInstant(ps, 1, start);
            bindInstant(ps, 2, end);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapOrder(rs));
                }
            }
        }
        return result;
    }

    public List<Order> findTodayByStatus(OrderStatus status, boolean ascending) throws SQLException {
        Instant[] range = FormatUtil.wibDayRange(FormatUtil.todayWib());
        String table = db.isPostgres() ? "public.orders" : "orders";
        String dir = ascending ? "ASC" : "DESC";
        String sql = "SELECT id, queue_number, items, total_price, payment_method, cash_received, change_amount, status, created_at "
                + "FROM " + table + " WHERE status = ? AND created_at >= ? AND created_at <= ? ORDER BY created_at " + dir;
        List<Order> result = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            bindInstant(ps, 2, range[0]);
            bindInstant(ps, 3, range[1]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapOrder(rs));
                }
            }
        }
        return result;
    }

    public int updateStatus(String orderId, OrderStatus expectedCurrent, OrderStatus nextStatus) throws SQLException {
        String table = db.isPostgres() ? "public.orders" : "orders";
        String idExpr = db.isPostgres() ? "?::uuid" : "?";
        String sql = expectedCurrent == null
                ? "UPDATE " + table + " SET status = ? WHERE id = " + idExpr
                : "UPDATE " + table + " SET status = ? WHERE id = " + idExpr + " AND status = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nextStatus.name());
            ps.setString(2, orderId);
            if (expectedCurrent != null) {
                ps.setString(3, expectedCurrent.name());
            }
            return ps.executeUpdate();
        }
    }

    public void resetQueueCounter() throws SQLException {
        LocalDate today = FormatUtil.todayWib();
        try (Connection conn = db.getConnection()) {
            if (db.isPostgres()) {
                try (PreparedStatement ensure = conn.prepareStatement(
                        "INSERT INTO public.queue_state (id) VALUES (1) ON CONFLICT (id) DO NOTHING")) {
                    ensure.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE public.queue_state SET current_number = 0, last_reset_date = ? WHERE id = 1")) {
                    ps.setDate(1, Date.valueOf(today));
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ensure = conn.prepareStatement(
                        "INSERT OR IGNORE INTO queue_state (id, current_number, last_reset_date) VALUES (1, 0, ?)")) {
                    ensure.setString(1, today.toString());
                    ensure.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE queue_state SET current_number = 0, last_reset_date = ? WHERE id = 1")) {
                    ps.setString(1, today.toString());
                    ps.executeUpdate();
                }
            }
        }
    }

    private void bindInstant(PreparedStatement ps, int index, Instant instant) throws SQLException {
        if (db.isPostgres()) {
            ps.setTimestamp(index, Timestamp.from(instant));
        } else {
            ps.setString(index, instant.toString());
        }
    }

    private Order mapOrder(ResultSet rs) throws SQLException {
        String id = rs.getString("id");
        String queueNumber = rs.getString("queue_number");
        List<OrderItem> items = JsonUtil.parseItemsJson(rs.getString("items"));
        int totalPrice = rs.getInt("total_price");
        PaymentMethod method = PaymentMethod.fromDb(rs.getString("payment_method"));
        int cashVal = rs.getInt("cash_received");
        Integer cashReceived = rs.wasNull() ? null : cashVal;
        int changeVal = rs.getInt("change_amount");
        Integer changeAmount = rs.wasNull() ? null : changeVal;
        OrderStatus status = OrderStatus.fromDb(rs.getString("status"));
        Instant createdAt = db.isPostgres()
                ? rs.getTimestamp("created_at").toInstant()
                : Instant.parse(rs.getString("created_at"));

        return new Order(id, queueNumber, items, totalPrice, method, cashReceived, changeAmount, status, createdAt);
    }
}

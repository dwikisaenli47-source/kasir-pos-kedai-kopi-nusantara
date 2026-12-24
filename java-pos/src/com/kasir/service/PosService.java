package com.kasir.service;

import com.kasir.data.OrderDao;
import com.kasir.data.ProductDao;
import com.kasir.model.Order;
import com.kasir.model.OrderItem;
import com.kasir.model.OrderStatus;
import com.kasir.model.PaymentMethod;
import com.kasir.model.Product;
import com.kasir.util.FileLogger;
import com.kasir.util.FormatUtil;
import com.kasir.util.InsufficientCashException;
import com.kasir.util.OrderCalculator;
import com.kasir.util.PosValidationException;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class PosService {
    private final ProductDao productDao;
    private final OrderDao orderDao;

    public PosService() {
        this(new ProductDao(), new OrderDao());
    }

    public PosService(ProductDao productDao, OrderDao orderDao) {
        this.productDao = productDao;
        this.orderDao = orderDao;
    }

    public List<Product> listProducts() throws SQLException {
        return productDao.findAll();
    }

    public Product saveProduct(String id, String name, int price, String category)
            throws SQLException, PosValidationException {
        String cleanName = (name == null) ? "" : name.trim();
        if (cleanName.isEmpty()) {
            throw new PosValidationException("Nama menu tidak boleh kosong.");
        }
        if (price < 0) {
            throw new PosValidationException("Harga menu tidak boleh negatif.");
        }
        String cleanCat = (category == null || category.isBlank()) ? "Umum" : category.trim();

        if (id == null || id.isBlank()) {
            Product created = productDao.insert(new Product(cleanName, price, cleanCat));
            FileLogger.log("INFO", "Menu baru ditambahkan: " + created.getSummary());
            return created;
        }
        Product updated = new Product(id, cleanName, price, cleanCat, true, Instant.now());
        productDao.update(updated);
        FileLogger.log("INFO", "Menu diperbarui: " + cleanName + " (" + FormatUtil.formatRupiah(price) + ")");
        return updated;
    }

    public void toggleProductAvailability(String productId, boolean available) throws SQLException {
        productDao.setAvailable(productId, available);
        FileLogger.log("INFO", "Status menu diubah: " + productId + " -> " + (available ? "Tersedia" : "Habis"));
    }

    public void deleteProduct(String productId, String productName) throws SQLException {
        productDao.delete(productId);
        FileLogger.log("WARN", "Menu dihapus: " + productName);
    }

    public Order checkout(List<OrderItem> cart, PaymentMethod paymentMethod, int cashReceivedInput)
            throws SQLException, PosValidationException, InsufficientCashException {
        if (cart == null || cart.isEmpty()) {
            throw new PosValidationException("Keranjang pesanan masih kosong.");
        }

        int total = OrderCalculator.sumSubtotalRecursive(cart, 0);
        if (total < 0) {
            throw new PosValidationException("Total pesanan tidak valid.");
        }

        Integer cashReceived = null;
        Integer changeAmount = null;
        if (paymentMethod == PaymentMethod.TUNAI) {
            if (cashReceivedInput < total) {
                throw new InsufficientCashException(total, cashReceivedInput);
            }
            cashReceived = cashReceivedInput;
            changeAmount = cashReceivedInput - total;
        }

        Order order = orderDao.createOrderWithQueue(cart, total, paymentMethod, cashReceived, changeAmount);
        FileLogger.log("ORDER", "Transaksi baru " + order.getSummary() + " (" + paymentMethod.name() + ")");
        return order;
    }

    public List<Order> getTodayOrdersByStatus(OrderStatus status, boolean ascending) throws SQLException {
        return orderDao.findTodayByStatus(status, ascending);
    }

    public List<Order> getOrdersByPeriod(String period) throws SQLException {
        Instant[] range = FormatUtil.wibPeriodRange(period, FormatUtil.todayWib());
        return orderDao.findByRange(range[0], range[1], false);
    }

    public List<Order> getOrdersByDate(LocalDate date) throws SQLException {
        Instant[] range = FormatUtil.wibDayRange(date);
        return orderDao.findByRange(range[0], range[1], false);
    }

    public void markReady(Order order) throws SQLException {
        orderDao.updateStatus(order.getId(), OrderStatus.PREPARING, OrderStatus.READY);
        FileLogger.log("KDS", "Pesanan siap diambil: " + order.getQueueNumber());
    }

    public void undoReady(String orderId, String queueNumber) throws SQLException {
        orderDao.updateStatus(orderId, OrderStatus.READY, OrderStatus.PREPARING);
        FileLogger.log("KDS", "Undo siap diambil -> PREPARING: " + queueNumber);
    }

    public void markCompleted(Order order) throws SQLException {
        orderDao.updateStatus(order.getId(), null, OrderStatus.COMPLETED);
        FileLogger.log("KASIR", "Pesanan selesai diserahkan: " + order.getQueueNumber());
    }

    public void voidOrder(Order order) throws SQLException {
        orderDao.updateStatus(order.getId(), null, OrderStatus.VOID);
        FileLogger.log("VOID", "Transaksi dibatalkan (VOID): " + order.getQueueNumber());
    }

    public void resetQueue() throws SQLException {
        orderDao.resetQueueCounter();
        FileLogger.log("QUEUE", "Nomor antrean direset ke A-01.");
    }
}

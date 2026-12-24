package com.kasir.model;

import com.kasir.util.FormatUtil;
import com.kasir.util.OrderCalculator;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Order extends BaseEntity implements Payable {
    private String queueNumber;
    private final List<OrderItem> items;
    private int totalPrice;
    private PaymentMethod paymentMethod;
    private Integer cashReceived;
    private Integer changeAmount;
    private OrderStatus status;

    public Order(
            String id,
            String queueNumber,
            List<OrderItem> items,
            int totalPrice,
            PaymentMethod paymentMethod,
            Integer cashReceived,
            Integer changeAmount,
            OrderStatus status,
            Instant createdAt
    ) {
        super(id, createdAt);
        this.queueNumber = queueNumber;
        this.items = new ArrayList<>(items == null ? List.of() : items);
        this.totalPrice = totalPrice;
        this.paymentMethod = paymentMethod;
        this.cashReceived = cashReceived;
        this.changeAmount = changeAmount;
        this.status = (status == null) ? OrderStatus.PREPARING : status;
    }

    public String getQueueNumber() {
        return queueNumber;
    }

    public void setQueueNumber(String queueNumber) {
        this.queueNumber = queueNumber;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public int getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(int totalPrice) {
        this.totalPrice = totalPrice;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public Integer getCashReceived() {
        return cashReceived;
    }

    public void setCashReceived(Integer cashReceived) {
        this.cashReceived = cashReceived;
    }

    public Integer getChangeAmount() {
        return changeAmount;
    }

    public void setChangeAmount(Integer changeAmount) {
        this.changeAmount = changeAmount;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    @Override
    public int calculateSubtotal() {
        return OrderCalculator.sumSubtotalRecursive(items, 0);
    }

    @Override
    public String toReceiptLine() {
        return queueNumber + " | " + paymentMethod.name() + " | " + FormatUtil.formatRupiah(totalPrice)
                + " | " + status.getLabel();
    }

    @Override
    public String getSummary() {
        int qty = OrderCalculator.sumQtyRecursive(items, 0);
        return queueNumber + " (" + qty + " item) - " + FormatUtil.formatRupiah(totalPrice)
                + " [" + status.getLabel() + "]";
    }
}

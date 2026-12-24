package com.kasir.util;

import com.kasir.model.OrderItem;
import com.kasir.model.Payable;
import java.util.List;

public final class OrderCalculator {
    private OrderCalculator() {
    }

    /** Menghitung total harga item secara rekursif. */
    public static int sumSubtotalRecursive(List<OrderItem> items, int index) {
        if (items == null || index >= items.size()) {
            return 0; // base case
        }
        return items.get(index).calculateSubtotal() + sumSubtotalRecursive(items, index + 1);
    }

    /** Menghitung total kuantitas item secara rekursif. */
    public static int sumQtyRecursive(List<OrderItem> items, int index) {
        if (items == null || index >= items.size()) {
            return 0; // base case
        }
        return items.get(index).getQty() + sumQtyRecursive(items, index + 1);
    }

    /** Pemanggilan polimorfik rekursif untuk daftar objek Payable (OrderItem maupun Order). */
    public static int sumPayablesRecursive(List<? extends Payable> payables, int index) {
        if (payables == null || index >= payables.size()) {
            return 0; // base case
        }
        return payables.get(index).calculateSubtotal() + sumPayablesRecursive(payables, index + 1);
    }
}

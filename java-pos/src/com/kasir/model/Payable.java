package com.kasir.model;

public interface Payable {
    int calculateSubtotal();

    String toReceiptLine();
}

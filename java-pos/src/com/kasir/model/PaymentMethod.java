package com.kasir.model;

public enum PaymentMethod {
    TUNAI("Tunai"),
    QRIS("QRIS");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static PaymentMethod fromDb(String value) {
        return "QRIS".equalsIgnoreCase(value) ? QRIS : TUNAI;
    }
}

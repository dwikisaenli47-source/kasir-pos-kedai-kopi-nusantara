package com.kasir.model;

public enum OrderStatus {
    PREPARING("Diproses"),
    READY("Siap Diambil"),
    COMPLETED("Selesai"),
    VOID("Dibatalkan");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static OrderStatus fromDb(String value) {
        if (value == null) return PREPARING;
        for (OrderStatus s : values()) {
            if (s.name().equalsIgnoreCase(value.trim())) {
                return s;
            }
        }
        return PREPARING;
    }
}

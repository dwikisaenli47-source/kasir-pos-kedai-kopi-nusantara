package com.kasir.util;

public class InsufficientCashException extends Exception {
    private final int required;
    private final int received;

    public InsufficientCashException(int required, int received) {
        super("Uang diterima kurang " + FormatUtil.formatRupiah(required - received)
                + " (Total: " + FormatUtil.formatRupiah(required)
                + ", Diterima: " + FormatUtil.formatRupiah(received) + ").");
        this.required = required;
        this.received = received;
    }

    public int getRequired() {
        return required;
    }

    public int getReceived() {
        return received;
    }
}

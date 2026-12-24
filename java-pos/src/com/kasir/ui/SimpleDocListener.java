package com.kasir.ui;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

final class SimpleDocListener implements DocumentListener {
    private final Runnable callback;

    private SimpleDocListener(Runnable callback) {
        this.callback = callback;
    }

    static DocumentListener of(Runnable callback) {
        return new SimpleDocListener(callback);
    }

    @Override
    public void insertUpdate(DocumentEvent e) {
        callback.run();
    }

    @Override
    public void removeUpdate(DocumentEvent e) {
        callback.run();
    }

    @Override
    public void changedUpdate(DocumentEvent e) {
        callback.run();
    }
}

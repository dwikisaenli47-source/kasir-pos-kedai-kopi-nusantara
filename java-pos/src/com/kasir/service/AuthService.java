package com.kasir.service;

public class AuthService {
    public enum UserRole {
        OWNER("Owner (Rekap & Semua Mode)"),
        KASIR("Kasir"),
        DISPLAY("Display / Dapur");

        private final String label;

        UserRole(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final String ownerPassword;
    private final String kasirPassword;
    private final String displayPassword;

    public AuthService() {
        this.ownerPassword = envOrDefault("OWNER_PASSWORD", "owner123");
        this.kasirPassword = envOrDefault("KASIR_PASSWORD", "kasir123");
        this.displayPassword = envOrDefault("DISPLAY_PASSWORD", "display123");
    }

    private static String envOrDefault(String key, String fallback) {
        String val = System.getenv(key);
        return (val == null || val.isBlank()) ? fallback : val.trim();
    }

    public UserRole authenticate(UserRole targetRole, String inputPassword) {
        String pw = (inputPassword == null) ? "" : inputPassword.trim();
        if (pw.isEmpty()) return null;

        if (targetRole == UserRole.OWNER) {
            return ownerPassword.equals(pw) ? UserRole.OWNER : null;
        }
        if (targetRole == UserRole.KASIR) {
            if (kasirPassword.equals(pw)) return UserRole.KASIR;
            if (ownerPassword.equals(pw)) return UserRole.OWNER;
            return null;
        }
        if (displayPassword.equals(pw)) return UserRole.DISPLAY;
        if (ownerPassword.equals(pw)) return UserRole.OWNER;
        return null;
    }
}

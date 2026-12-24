package com.kasir.data;

import com.kasir.util.FileLogger;
import com.kasir.util.FormatUtil;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.Properties;
import java.util.UUID;

public final class DatabaseManager {
    private static DatabaseManager instance;

    private final boolean postgres;
    private final String jdbcUrl;
    private final String user;
    private final String password;
    private final String engineLabel;

    private DatabaseManager(boolean postgres, String jdbcUrl, String user, String password, String engineLabel) {
        this.postgres = postgres;
        this.jdbcUrl = jdbcUrl;
        this.user = user;
        this.password = password;
        this.engineLabel = engineLabel;
    }

    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            instance = initializeDefault();
        }
        return instance;
    }

    public static synchronized void overrideSqliteForTest(String sqliteFilePath) throws SQLException {
        String url = "jdbc:sqlite:" + sqliteFilePath;
        DatabaseManager mgr = new DatabaseManager(false, url, "", "", "SQLite Lokal (Test)");
        try (Connection conn = mgr.getConnection()) {
            mgr.initSqliteSchemaAndSeed(conn);
        }
        instance = mgr;
    }

    private static DatabaseManager initializeDefault() {
        Properties props = loadProperties();
        String pgUrl = firstNonBlank(System.getenv("SUPABASE_JDBC_URL"), props.getProperty("db.url"));
        String pgUser = firstNonBlank(System.getenv("SUPABASE_JDBC_USER"), props.getProperty("db.user"));
        String pgPass = firstNonBlank(System.getenv("SUPABASE_JDBC_PASSWORD"), props.getProperty("db.password"));
        String sqlitePath = firstNonBlank(props.getProperty("db.sqlite.path"), "kasir_local.db");

        if (!pgUrl.isBlank() && !pgUrl.contains("HOST") && !pgPass.equals("YOUR_PASSWORD")) {
            DriverManager.setLoginTimeout(5);
            try {
                Class.forName("org.postgresql.Driver");
                Properties pgProps = new Properties();
                if (!pgUser.isBlank()) pgProps.setProperty("user", pgUser);
                if (!pgPass.isBlank()) pgProps.setProperty("password", pgPass);
                pgProps.setProperty("connectTimeout", "5");
                pgProps.setProperty("socketTimeout", "10");
                try (Connection test = DriverManager.getConnection(pgUrl, pgProps)) {
                    if (test.isValid(3)) {
                        FileLogger.log("INFO", "Terhubung ke JDBC PostgreSQL (Supabase).");
                        return new DatabaseManager(true, pgUrl, pgUser, pgPass, "PostgreSQL (Supabase)");
                    }
                }
            } catch (ClassNotFoundException | SQLException ex) {
                FileLogger.log("WARN", "PostgreSQL tidak tersedia, beralih ke SQLite lokal: " + ex.getMessage());
            }
        }

        String sqliteUrl = "jdbc:sqlite:" + sqlitePath;
        DatabaseManager mgr = new DatabaseManager(false, sqliteUrl, "", "", "SQLite Lokal (" + sqlitePath + ")");
        try (Connection conn = mgr.getConnection()) {
            mgr.initSqliteSchemaAndSeed(conn);
            FileLogger.log("INFO", "Menggunakan database fallback " + sqliteUrl);
        } catch (SQLException ex) {
            throw new RuntimeException("Gagal menginisialisasi database SQLite: " + ex.getMessage(), ex);
        }
        return mgr;
    }

    private static Properties loadProperties() {
        Properties props = new Properties();
        Path[] candidates = {
                Path.of("db.properties"),
                Path.of("java-pos", "db.properties")
        };
        for (Path p : candidates) {
            if (Files.exists(p)) {
                try (InputStream in = Files.newInputStream(p)) {
                    props.load(in);
                } catch (IOException ignored) {
                }
                break;
            }
        }
        return props;
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) return a.trim();
        if (b != null && !b.isBlank()) return b.trim();
        return "";
    }

    public Connection getConnection() throws SQLException {
        if (postgres) {
            Properties pgProps = new Properties();
            if (!user.isBlank()) pgProps.setProperty("user", user);
            if (!password.isBlank()) pgProps.setProperty("password", password);
            pgProps.setProperty("connectTimeout", "5");
            pgProps.setProperty("socketTimeout", "10");
            return DriverManager.getConnection(jdbcUrl, pgProps);
        }
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException ex) {
            throw new SQLException("Driver SQLite JDBC tidak ditemukan.", ex);
        }
        return DriverManager.getConnection(jdbcUrl);
    }

    public boolean isPostgres() {
        return postgres;
    }

    public String getEngineLabel() {
        return engineLabel;
    }

    private void initSqliteSchemaAndSeed(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS products (
                        id TEXT PRIMARY KEY,
                        name TEXT NOT NULL,
                        price INTEGER NOT NULL CHECK (price >= 0),
                        category TEXT NOT NULL DEFAULT 'Umum',
                        is_available INTEGER NOT NULL DEFAULT 1,
                        created_at TEXT NOT NULL
                    )
                    """);
            st.execute("""
                    CREATE TABLE IF NOT EXISTS orders (
                        id TEXT PRIMARY KEY,
                        queue_number TEXT NOT NULL,
                        items TEXT NOT NULL,
                        total_price INTEGER NOT NULL CHECK (total_price >= 0),
                        payment_method TEXT NOT NULL CHECK (payment_method IN ('TUNAI', 'QRIS')),
                        cash_received INTEGER,
                        change_amount INTEGER,
                        status TEXT NOT NULL DEFAULT 'PREPARING'
                            CHECK (status IN ('PREPARING', 'READY', 'COMPLETED', 'VOID')),
                        created_at TEXT NOT NULL
                    )
                    """);
            st.execute("""
                    CREATE TABLE IF NOT EXISTS queue_state (
                        id INTEGER PRIMARY KEY CHECK (id = 1),
                        current_number INTEGER NOT NULL DEFAULT 0,
                        last_reset_date TEXT NOT NULL
                    )
                    """);
        }

        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT OR IGNORE INTO queue_state (id, current_number, last_reset_date) VALUES (1, 0, ?)")) {
            ps.setString(1, FormatUtil.todayWib().toString());
            ps.executeUpdate();
        }

        int count = 0;
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM products")) {
            if (rs.next()) count = rs.getInt(1);
        }

        if (count == 0) {
            String[][] seeds = {
                    {"Es Kopi Susu Gula Aren", "22000", "Minuman"},
                    {"Americano", "18000", "Minuman"},
                    {"Matcha Latte", "25000", "Minuman"},
                    {"Roti Bakar Cokelat Keju", "20000", "Makanan"},
                    {"Kentang Goreng", "16000", "Makanan"}
            };
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO products (id, name, price, category, is_available, created_at) VALUES (?, ?, ?, ?, 1, ?)")) {
                for (String[] row : seeds) {
                    ps.setString(1, UUID.randomUUID().toString());
                    ps.setString(2, row[0]);
                    ps.setInt(3, Integer.parseInt(row[1]));
                    ps.setString(4, row[2]);
                    ps.setString(5, Instant.now().toString());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
    }
}

Kedai Kopi Nusantara — Aplikasi Desktop Java 17 POS (PBO)
==========================================================

Prasyarat:
- Java JDK 17 atau lebih baru (pastikan perintah `java` dan `javac` tersedia di PATH).

Cara Menjalankan (Windows):
1. Ekstrak folder `java-pos`.
2. Klik ganda `run.bat`.
   - Saat pertama kali dijalankan, `run.bat` otomatis mengunduh driver JDBC resmi
     (PostgreSQL & SQLite) dari Maven Central ke folder `lib\`.
   - Aplikasi akan dikompilasi ke `bin\` dan langsung terbuka.

Mode Database (JDBC):
- Default (Offline / Tanpa Konfigurasi): Otomatis memakai SQLite lokal (`kasir_local.db`)
  lengkap dengan 5 menu contoh.
- Sinkron ke Supabase (PostgreSQL): Salin `db.properties.example` menjadi `db.properties`,
  lalu isi `db.url`, `db.user`, dan `db.password` dari project Supabase Anda.

Akun Default (bisa di-override lewat env var OWNER_PASSWORD / KASIR_PASSWORD / DISPLAY_PASSWORD):
- Owner           : owner123
- Kasir           : kasir123
- Display / Dapur : display123

Catatan:
- Paket ini sengaja TIDAK menyertakan `db.properties` atau kredensial rahasia.
- Log aktivitas tersimpan otomatis di `logs\kasir-activity.log`.
- Struk (.txt) dan laporan penjualan (.csv/.html) tersimpan di `reports\`.

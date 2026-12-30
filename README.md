# Web POS Kasir — Kedai Kopi Nusantara

Sistem Web Point of Sale (POS) terintegrasi berbasis React 19, TypeScript, Vite, Tailwind CSS v4, dan Supabase (PostgreSQL, Auth, RLS, RPC, & Realtime) untuk kebutuhan operasional kedai kopi serta tugas akhir mata kuliah **Pemrograman Berorientasi Objek (PBO)** — Universitas Muhammadiyah Prof. Dr. Hamka (UHAMKA).

- **Live Demo:** https://kasir-weld-nine.vercel.app
- **Repository:** https://github.com/dwikisaenli47-source/kasir-pos-kedai-kopi-nusantara

## Fitur & Mode Operasi

| Rute | Mode | Akses Akun | Fungsi Utama |
| --- | --- | --- | --- |
| `/` | Portal Akses | Publik (modal password per mode) | Memilih mode perangkat tanpa kolom email |
| `/kasir` | Kasir | `kasir@toko.internal` atau `owner@toko.internal` | Filter/cari menu, keranjang + catatan, bayar Tunai/QRIS, struk digital (salin teks), serahkan pesanan `READY`, reset antrean |
| `/dapur` | Tablet Dapur (KDS) | `display@toko.internal` atau `owner@toko.internal` | Antrean masak `PREPARING` real-time, tombol *Siap Diambil* + *Undo* 5 detik, Screen Wake Lock, PWA manifest |
| `/antrian` | Layar Antrean 16:9 | `display@toko.internal` atau `owner@toko.internal` | Tampilan dua kolom kontras tinggi (*Sedang Diproses* & *Siap Diambil*) tanpa data harga/sensitif |
| `/rekap` | Rekap & Kelola Menu | `owner@toko.internal` | Ringkasan omzet WIB (non-`VOID`), menu terlaris, riwayat transaksi + *Void*, CRUD menu & toggle *Tersedia/Habis* |

> **Catatan Pelaporan:** Proyek ini berbasis web sehingga tidak menggunakan Jasper/iReport. Laporan omzet, menu terlaris, riwayat transaksi, dan salin teks struk tersedia langsung pada halaman `/rekap` dan `/kasir`.

## Cara Menjalankan di Lokal

1. Pastikan **Node.js** (disarankan v18+) sudah terpasang.
2. Clone repository atau ekstrak ZIP source, lalu masuk ke folder proyek:
   ```bash
   npm install
   ```
3. Siapkan database Supabase:
   - Buat proyek baru di Supabase dan jalankan skrip [`supabase/schema.sql`](supabase/schema.sql) di **SQL Editor**.
   - Buat 3 akun pengguna pada **Authentication → Users** (centang *Auto Confirm User*):
     - `owner@toko.internal`
     - `kasir@toko.internal`
     - `display@toko.internal`
4. Salin `.env.example` menjadi `.env`, lalu isi kredensial **publik** frontend saja:
   ```env
   VITE_SUPABASE_URL=https://your-project.supabase.co
   VITE_SUPABASE_ANON_KEY=your-anon-or-publishable-key
   ```
   Jangan pernah menaruh `SERVICE_ROLE_KEY` atau URL database di file `.env` frontend.
5. Jalankan server pengembangan atau build produksi:
   ```bash
   npm run dev      # pengembangan lokal (default http://localhost:5173)
   npm run build    # type-check TypeScript + build produksi ke dist/
   npm run preview  # pratinjau hasil build produksi
   ```

## Kelompok (Kelas 3A — Sistem dan Teknologi Informasi)

- **Azdwiki Saenli** (`2503045009`) — Ketua
- **Abdulkarim Khuzaimah** (`2503045019`)
- **Givan Rizky** (`2503045043`)

Dosen Pengampu: **Tirta Anhari, S.T., M.Kom.**

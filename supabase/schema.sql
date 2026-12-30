-- Skema Database PostgreSQL (Supabase) — Web POS Kasir Kedai Kopi Nusantara
-- File dokumentasi & reproduksi skema (idempoten). Tidak memuat kredensial apa pun.
--
-- Prasyarat Auth (buat manual di Supabase Dashboard -> Authentication -> Users):
--   1. owner@toko.internal   (Auto Confirm User)
--   2. kasir@toko.internal   (Auto Confirm User)
--   3. display@toko.internal (Auto Confirm User)

-- 1. Tabel Menu / Produk
create table if not exists public.products (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  price integer not null check (price >= 0),
  category text not null default 'Umum',
  is_available boolean not null default true,
  created_at timestamptz not null default now()
);

-- 2. Tabel Pesanan / Transaksi
create table if not exists public.orders (
  id uuid primary key default gen_random_uuid(),
  queue_number text not null,
  items jsonb not null,
  total_price integer not null check (total_price >= 0),
  payment_method text not null check (payment_method in ('TUNAI', 'QRIS')),
  cash_received integer,
  change_amount integer,
  status text not null default 'PREPARING'
    check (status in ('PREPARING', 'READY', 'COMPLETED', 'VOID')),
  created_at timestamptz not null default now()
);

-- 3. Tabel Counter Antrean Harian (1 baris id = 1, zona waktu WIB)
create table if not exists public.queue_state (
  id integer primary key default 1 check (id = 1),
  current_number integer not null default 0,
  last_reset_date date not null default (now() at time zone 'Asia/Jakarta')::date
);

insert into public.queue_state (id, current_number, last_reset_date)
values (1, 0, (now() at time zone 'Asia/Jakarta')::date)
on conflict (id) do nothing;

-- 4. RPC: Buat pesanan & nomor antrean atomik (A-01, reset harian WIB)
create or replace function public.create_order_with_queue(
  p_items jsonb,
  p_total_price integer,
  p_payment_method text,
  p_cash_received integer default null,
  p_change_amount integer default null
)
returns public.orders
language plpgsql
security definer
set search_path = public
as $$
declare
  v_email text := lower(coalesce(auth.jwt() ->> 'email', ''));
  v_today date := (now() at time zone 'Asia/Jakarta')::date;
  v_state public.queue_state%rowtype;
  v_next_num integer;
  v_queue_number text;
  v_new_order public.orders%rowtype;
begin
  if v_email not in ('owner@toko.internal', 'kasir@toko.internal') then
    raise exception 'Akses ditolak';
  end if;

  if jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) = 0 then
    raise exception 'Keranjang pesanan tidak boleh kosong';
  end if;

  if p_total_price < 0 then
    raise exception 'Total harga tidak valid';
  end if;

  if p_payment_method not in ('TUNAI', 'QRIS') then
    raise exception 'Metode pembayaran tidak valid';
  end if;

  select * into v_state
  from public.queue_state
  where id = 1
  for update;

  if v_state.last_reset_date < v_today then
    v_next_num := 1;
  else
    v_next_num := v_state.current_number + 1;
  end if;

  update public.queue_state
  set current_number = v_next_num,
      last_reset_date = v_today
  where id = 1;

  v_queue_number := 'A-' || lpad(v_next_num::text, 2, '0');

  insert into public.orders (
    queue_number,
    items,
    total_price,
    payment_method,
    cash_received,
    change_amount,
    status
  )
  values (
    v_queue_number,
    p_items,
    p_total_price,
    p_payment_method,
    p_cash_received,
    p_change_amount,
    'PREPARING'
  )
  returning * into v_new_order;

  return v_new_order;
end;
$$;

-- 5. RPC: Reset manual counter antrean ke 0 (pesanan berikutnya menjadi A-01)
create or replace function public.reset_queue_counter()
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_email text := lower(coalesce(auth.jwt() ->> 'email', ''));
begin
  if v_email not in ('owner@toko.internal', 'kasir@toko.internal') then
    raise exception 'Akses ditolak';
  end if;

  update public.queue_state
  set current_number = 0,
      last_reset_date = (now() at time zone 'Asia/Jakarta')::date
  where id = 1;
end;
$$;

-- 6. Row Level Security (RLS)
alter table public.products enable row level security;
alter table public.orders enable row level security;
alter table public.queue_state enable row level security;

-- Policy: products
drop policy if exists "products_select_authenticated" on public.products;
create policy "products_select_authenticated"
  on public.products for select
  to authenticated
  using (true);

drop policy if exists "products_owner_all" on public.products;
create policy "products_owner_all"
  on public.products for all
  to authenticated
  using (lower(coalesce(auth.jwt() ->> 'email', '')) = 'owner@toko.internal')
  with check (lower(coalesce(auth.jwt() ->> 'email', '')) = 'owner@toko.internal');

-- Policy: orders
drop policy if exists "orders_owner_all" on public.orders;
create policy "orders_owner_all"
  on public.orders for all
  to authenticated
  using (lower(coalesce(auth.jwt() ->> 'email', '')) = 'owner@toko.internal')
  with check (lower(coalesce(auth.jwt() ->> 'email', '')) = 'owner@toko.internal');

drop policy if exists "orders_staff_select_today_wib" on public.orders;
create policy "orders_staff_select_today_wib"
  on public.orders for select
  to authenticated
  using (
    lower(coalesce(auth.jwt() ->> 'email', '')) in ('kasir@toko.internal', 'display@toko.internal')
    and (created_at at time zone 'Asia/Jakarta')::date = (now() at time zone 'Asia/Jakarta')::date
  );

drop policy if exists "orders_kasir_update_today_wib" on public.orders;
create policy "orders_kasir_update_today_wib"
  on public.orders for update
  to authenticated
  using (
    lower(coalesce(auth.jwt() ->> 'email', '')) = 'kasir@toko.internal'
    and (created_at at time zone 'Asia/Jakarta')::date = (now() at time zone 'Asia/Jakarta')::date
  )
  with check (status in ('PREPARING', 'READY', 'COMPLETED'));

drop policy if exists "orders_display_update_today_wib" on public.orders;
create policy "orders_display_update_today_wib"
  on public.orders for update
  to authenticated
  using (
    lower(coalesce(auth.jwt() ->> 'email', '')) = 'display@toko.internal'
    and (created_at at time zone 'Asia/Jakarta')::date = (now() at time zone 'Asia/Jakarta')::date
    and status in ('PREPARING', 'READY')
  )
  with check (status in ('PREPARING', 'READY'));

-- Policy: queue_state
drop policy if exists "queue_state_select_owner_kasir" on public.queue_state;
create policy "queue_state_select_owner_kasir"
  on public.queue_state for select
  to authenticated
  using (lower(coalesce(auth.jwt() ->> 'email', '')) in ('owner@toko.internal', 'kasir@toko.internal'));

-- 7. Supabase Realtime (orders & products)
alter table public.orders replica identity full;

do $$
begin
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'orders'
  ) then
    alter publication supabase_realtime add table public.orders;
  end if;

  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'products'
  ) then
    alter publication supabase_realtime add table public.products;
  end if;
end;
$$;

-- 8. Seed 5 menu contoh hanya jika tabel products masih kosong
insert into public.products (name, price, category, is_available)
select * from (
  values
    ('Es Kopi Susu Gula Aren', 22000, 'Minuman', true),
    ('Americano', 18000, 'Minuman', true),
    ('Matcha Latte', 25000, 'Minuman', true),
    ('Roti Bakar Cokelat Keju', 20000, 'Makanan', true),
    ('Kentang Goreng', 16000, 'Makanan', true)
) as seed(name, price, category, is_available)
where not exists (select 1 from public.products);

import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';
import {
  Ban,
  BarChart3,
  ChevronDown,
  ChevronUp,
  Edit3,
  Loader2,
  Package,
  Plus,
  Receipt,
  Trash2,
} from 'lucide-react';
import { supabase } from '../lib/supabase';
import {
  formatRupiah,
  formatWibDateTime,
  formatWibTime,
  getWibDateString,
  getWibDayRange,
  getWibPeriodRange,
  ORDER_STATUS_META,
  STORE_NAME,
} from '../lib/format';
import { LockButton } from '../components/LockButton';
import { ConfirmModal } from '../components/ConfirmModal';
import type { Order, Product } from '../types';

type RekapTab = 'omzet' | 'riwayat' | 'menu';
type PeriodFilter = 'today' | '7d' | 'month';

export function RekapPage() {
  const [activeTab, setActiveTab] = useState<RekapTab>('omzet');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  // Tab 1: Ringkasan Omzet
  const [period, setPeriod] = useState<PeriodFilter>('today');
  const [periodOrders, setPeriodOrders] = useState<Order[]>([]);
  const [loadingPeriod, setLoadingPeriod] = useState(true);

  // Tab 2: Riwayat Transaksi
  const [historyDate, setHistoryDate] = useState(() => getWibDateString());
  const [historyOrders, setHistoryOrders] = useState<Order[]>([]);
  const [loadingHistory, setLoadingHistory] = useState(true);
  const [expandedOrderId, setExpandedOrderId] = useState<string | null>(null);
  const [voidTarget, setVoidTarget] = useState<Order | null>(null);
  const [voiding, setVoiding] = useState(false);

  // Tab 3: Kelola Menu
  const [products, setProducts] = useState<Product[]>([]);
  const [loadingProducts, setLoadingProducts] = useState(true);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [menuName, setMenuName] = useState('');
  const [menuPrice, setMenuPrice] = useState('');
  const [menuCategory, setMenuCategory] = useState('Minuman');
  const [savingMenu, setSavingMenu] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<Product | null>(null);
  const [deletingMenu, setDeletingMenu] = useState(false);

  const fetchPeriodOrders = useCallback(async () => {
    setLoadingPeriod(true);
    const { start, end } = getWibPeriodRange(period);
    const { data, error } = await supabase
      .from('orders')
      .select('*')
      .gte('created_at', start)
      .lte('created_at', end)
      .order('created_at', { ascending: false });
    if (error) {
      setErrorMsg(`Gagal memuat ringkasan omzet: ${error.message}`);
    } else {
      setPeriodOrders((data as Order[]) ?? []);
    }
    setLoadingPeriod(false);
  }, [period]);

  const fetchHistoryOrders = useCallback(async () => {
    setLoadingHistory(true);
    const { start, end } = getWibDayRange(historyDate);
    const { data, error } = await supabase
      .from('orders')
      .select('*')
      .gte('created_at', start)
      .lte('created_at', end)
      .order('created_at', { ascending: false });
    if (error) {
      setErrorMsg(`Gagal memuat riwayat transaksi: ${error.message}`);
    } else {
      setHistoryOrders((data as Order[]) ?? []);
    }
    setLoadingHistory(false);
  }, [historyDate]);

  const fetchProducts = useCallback(async () => {
    setLoadingProducts(true);
    const { data, error } = await supabase
      .from('products')
      .select('*')
      .order('category', { ascending: true })
      .order('name', { ascending: true });
    if (error) {
      setErrorMsg(`Gagal memuat daftar menu: ${error.message}`);
    } else {
      setProducts((data as Product[]) ?? []);
    }
    setLoadingProducts(false);
  }, []);

  useEffect(() => {
    fetchPeriodOrders();
  }, [fetchPeriodOrders]);

  useEffect(() => {
    fetchHistoryOrders();
  }, [fetchHistoryOrders]);

  useEffect(() => {
    fetchProducts();
  }, [fetchProducts]);

  const summaryStats = useMemo(() => {
    const valid = periodOrders.filter((o) => o.status !== 'VOID');
    let totalOmzet = 0;
    let totalTunai = 0;
    let totalQris = 0;
    const itemMap = new Map<string, { name: string; qty: number; revenue: number }>();

    for (const order of valid) {
      totalOmzet += order.total_price;
      if (order.payment_method === 'TUNAI') totalTunai += order.total_price;
      if (order.payment_method === 'QRIS') totalQris += order.total_price;

      for (const item of order.items) {
        const key = item.name;
        const cur = itemMap.get(key) ?? { name: item.name, qty: 0, revenue: 0 };
        cur.qty += item.qty;
        cur.revenue += item.price * item.qty;
        itemMap.set(key, cur);
      }
    }

    const topItems = Array.from(itemMap.values()).sort(
      (a, b) => b.qty - a.qty || b.revenue - a.revenue
    );

    return {
      totalOmzet,
      count: valid.length,
      totalTunai,
      totalQris,
      topItems,
    };
  }, [periodOrders]);

  const handleConfirmVoid = async () => {
    if (!voidTarget) return;
    setVoiding(true);
    setErrorMsg(null);
    try {
      const { error } = await supabase
        .from('orders')
        .update({ status: 'VOID' })
        .eq('id', voidTarget.id);
      if (error) throw error;
      setVoidTarget(null);
      await Promise.all([fetchHistoryOrders(), fetchPeriodOrders()]);
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : 'Gagal membatalkan transaksi.'
      );
    } finally {
      setVoiding(false);
    }
  };

  const resetMenuForm = () => {
    setEditingId(null);
    setMenuName('');
    setMenuPrice('');
    setMenuCategory('Minuman');
  };

  const startEditProduct = (product: Product) => {
    setEditingId(product.id);
    setMenuName(product.name);
    setMenuPrice(String(product.price));
    setMenuCategory(product.category);
  };

  const handleSaveMenu = async (e: FormEvent) => {
    e.preventDefault();
    const cleanName = menuName.trim();
    const parsedPrice = Number.parseInt(menuPrice, 10);
    const cleanCategory = menuCategory.trim() || 'Umum';

    if (!cleanName || !Number.isFinite(parsedPrice) || parsedPrice < 0) {
      setErrorMsg('Nama menu dan harga (>= 0) wajib diisi dengan benar.');
      return;
    }

    setSavingMenu(true);
    setErrorMsg(null);
    try {
      if (editingId) {
        const { error } = await supabase
          .from('products')
          .update({ name: cleanName, price: parsedPrice, category: cleanCategory })
          .eq('id', editingId);
        if (error) throw error;
      } else {
        const { error } = await supabase.from('products').insert({
          name: cleanName,
          price: parsedPrice,
          category: cleanCategory,
          is_available: true,
        });
        if (error) throw error;
      }
      resetMenuForm();
      await fetchProducts();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Gagal menyimpan menu.');
    } finally {
      setSavingMenu(false);
    }
  };

  const handleToggleAvailability = async (product: Product) => {
    setErrorMsg(null);
    const nextValue = !product.is_available;
    setProducts((prev) =>
      prev.map((p) => (p.id === product.id ? { ...p, is_available: nextValue } : p))
    );
    const { error } = await supabase
      .from('products')
      .update({ is_available: nextValue })
      .eq('id', product.id);
    if (error) {
      setErrorMsg(`Gagal mengubah status menu: ${error.message}`);
      await fetchProducts();
    }
  };

  const handleConfirmDeleteMenu = async () => {
    if (!deleteTarget) return;
    setDeletingMenu(true);
    setErrorMsg(null);
    try {
      const { error } = await supabase
        .from('products')
        .delete()
        .eq('id', deleteTarget.id);
      if (error) throw error;
      if (editingId === deleteTarget.id) resetMenuForm();
      setDeleteTarget(null);
      await fetchProducts();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Gagal menghapus menu.');
    } finally {
      setDeletingMenu(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#FFFBF2] text-stone-900">
      <header className="sticky top-0 z-30 border-b border-[#E7DCC8] bg-[#FFFBF2]/95 backdrop-blur-xs">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 px-4 py-3 sm:px-6">
          <div>
            <h1 className="font-display text-xl font-extrabold text-stone-900">
              {STORE_NAME} — Rekap &amp; Kelola Menu
            </h1>
            <p className="text-xs font-medium text-stone-600">
              Dashboard Khusus Owner (Zona Waktu WIB)
            </p>
          </div>
          <LockButton variant="light" />
        </div>
      </header>

      <main className="mx-auto max-w-7xl space-y-6 px-4 py-6 sm:px-6">
        {errorMsg && (
          <div
            role="alert"
            className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm font-medium text-red-800"
          >
            {errorMsg}
          </div>
        )}

        <nav
          aria-label="Tab Rekap Owner"
          className="inline-flex flex-wrap gap-1.5 rounded-2xl border border-[#E7DCC8] bg-white p-1.5"
        >
          <button
            type="button"
            onClick={() => setActiveTab('omzet')}
            className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-bold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800 ${
              activeTab === 'omzet'
                ? 'bg-amber-800 text-white'
                : 'text-stone-700 hover:bg-amber-50'
            }`}
          >
            <BarChart3 className="h-4 w-4" aria-hidden="true" />
            <span>Ringkasan Omzet</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('riwayat')}
            className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-bold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800 ${
              activeTab === 'riwayat'
                ? 'bg-amber-800 text-white'
                : 'text-stone-700 hover:bg-amber-50'
            }`}
          >
            <Receipt className="h-4 w-4" aria-hidden="true" />
            <span>Riwayat Transaksi</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('menu')}
            className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-bold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800 ${
              activeTab === 'menu'
                ? 'bg-amber-800 text-white'
                : 'text-stone-700 hover:bg-amber-50'
            }`}
          >
            <Package className="h-4 w-4" aria-hidden="true" />
            <span>Kelola Menu</span>
          </button>
        </nav>

        {activeTab === 'omzet' && (
          <section className="space-y-6" aria-label="Ringkasan omzet">
            <div className="flex flex-wrap items-center gap-2">
              {(
                [
                  { id: 'today', label: 'Hari Ini' },
                  { id: '7d', label: '7 Hari Terakhir' },
                  { id: 'month', label: 'Bulan Ini' },
                ] as const
              ).map((opt) => (
                <button
                  key={opt.id}
                  type="button"
                  onClick={() => setPeriod(opt.id)}
                  className={`rounded-xl px-4 py-2 text-sm font-semibold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800 ${
                    period === opt.id
                      ? 'bg-stone-900 text-white'
                      : 'border border-[#E7DCC8] bg-white text-stone-700 hover:bg-amber-50'
                  }`}
                >
                  {opt.label}
                </button>
              ))}
            </div>

            {loadingPeriod ? (
              <div className="flex items-center justify-center rounded-2xl border border-[#E7DCC8] bg-white py-16 text-sm text-stone-600">
                <Loader2 className="mr-2 h-5 w-5 animate-spin text-amber-800" aria-hidden="true" />
                Menghitung omzet...
              </div>
            ) : (
              <>
                <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                  <div className="rounded-2xl border border-[#E7DCC8] bg-white p-5">
                    <p className="text-xs font-bold tracking-wide text-stone-500 uppercase">
                      Total Omzet (Non-VOID)
                    </p>
                    <p className="mt-2 font-display text-2xl font-extrabold text-amber-900 tabular-nums">
                      {formatRupiah(summaryStats.totalOmzet)}
                    </p>
                  </div>
                  <div className="rounded-2xl border border-[#E7DCC8] bg-white p-5">
                    <p className="text-xs font-bold tracking-wide text-stone-500 uppercase">
                      Jumlah Transaksi
                    </p>
                    <p className="mt-2 font-display text-2xl font-extrabold text-stone-900 tabular-nums">
                      {summaryStats.count}
                    </p>
                  </div>
                  <div className="rounded-2xl border border-[#E7DCC8] bg-white p-5">
                    <p className="text-xs font-bold tracking-wide text-stone-500 uppercase">
                      Total Tunai
                    </p>
                    <p className="mt-2 font-display text-2xl font-extrabold text-emerald-800 tabular-nums">
                      {formatRupiah(summaryStats.totalTunai)}
                    </p>
                  </div>
                  <div className="rounded-2xl border border-[#E7DCC8] bg-white p-5">
                    <p className="text-xs font-bold tracking-wide text-stone-500 uppercase">
                      Total QRIS
                    </p>
                    <p className="mt-2 font-display text-2xl font-extrabold text-stone-900 tabular-nums">
                      {formatRupiah(summaryStats.totalQris)}
                    </p>
                  </div>
                </div>

                <div className="rounded-2xl border border-[#E7DCC8] bg-white p-5">
                  <h2 className="font-display text-lg font-bold text-stone-900">
                    Menu Terlaris
                  </h2>
                  {summaryStats.topItems.length === 0 ? (
                    <p className="mt-3 text-sm text-stone-500">
                      Belum ada penjualan pada periode ini.
                    </p>
                  ) : (
                    <div className="mt-4 overflow-x-auto">
                      <table className="w-full border-collapse text-left text-sm">
                        <thead>
                          <tr className="border-b border-stone-200 text-xs font-bold tracking-wide text-stone-500 uppercase">
                            <th className="py-2.5 pr-4">Menu</th>
                            <th className="py-2.5 px-4 text-right">Qty Terjual</th>
                            <th className="py-2.5 pl-4 text-right">Kontribusi Omzet</th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-stone-100">
                          {summaryStats.topItems.map((row) => (
                            <tr key={row.name}>
                              <td className="py-3 pr-4 font-semibold text-stone-900">
                                {row.name}
                              </td>
                              <td className="py-3 px-4 text-right font-bold tabular-nums">
                                {row.qty}x
                              </td>
                              <td className="py-3 pl-4 text-right font-bold text-amber-900 tabular-nums">
                                {formatRupiah(row.revenue)}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              </>
            )}
          </section>
        )}

        {activeTab === 'riwayat' && (
          <section className="space-y-4" aria-label="Riwayat transaksi">
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-[#E7DCC8] bg-white p-4">
              <div className="flex items-center gap-3">
                <label
                  htmlFor="history-date-input"
                  className="text-sm font-bold text-stone-800"
                >
                  Tanggal (WIB):
                </label>
                <input
                  id="history-date-input"
                  type="date"
                  value={historyDate}
                  onChange={(e) => setHistoryDate(e.target.value)}
                  className="rounded-xl border border-stone-300 bg-white px-3 py-2 text-sm font-semibold text-stone-900 focus:border-amber-800 focus:outline-none focus:ring-2 focus:ring-amber-800/30"
                />
              </div>
              <span className="text-xs font-semibold text-stone-600 tabular-nums">
                Menampilkan {historyOrders.length} transaksi
              </span>
            </div>

            {loadingHistory ? (
              <div className="flex items-center justify-center rounded-2xl border border-[#E7DCC8] bg-white py-16 text-sm text-stone-600">
                <Loader2 className="mr-2 h-5 w-5 animate-spin text-amber-800" aria-hidden="true" />
                Memuat riwayat transaksi...
              </div>
            ) : historyOrders.length === 0 ? (
              <div className="rounded-2xl border border-[#E7DCC8] bg-white p-10 text-center text-sm text-stone-500">
                Tidak ada transaksi pada tanggal ini.
              </div>
            ) : (
              <div className="space-y-3">
                {historyOrders.map((order) => {
                  const statusMeta = ORDER_STATUS_META[order.status];
                  const expanded = expandedOrderId === order.id;

                  return (
                    <div
                      key={order.id}
                      className="rounded-2xl border border-[#E7DCC8] bg-white p-4"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-3">
                        <div className="flex flex-wrap items-center gap-3">
                          <span className="font-display text-xl font-extrabold text-amber-900 tabular-nums">
                            {order.queue_number}
                          </span>
                          <span className="text-xs font-semibold text-stone-500 tabular-nums">
                            {formatWibTime(order.created_at)} WIB
                          </span>
                          <span className="rounded-lg bg-stone-100 px-2.5 py-1 text-xs font-bold text-stone-800">
                            {order.payment_method}
                          </span>
                          <span
                            className={`rounded-lg border px-2.5 py-1 text-xs font-bold ${statusMeta.badgeClass}`}
                          >
                            {statusMeta.label}
                          </span>
                        </div>

                        <div className="flex flex-wrap items-center gap-2.5">
                          <span className="font-display text-lg font-extrabold text-stone-900 tabular-nums">
                            {formatRupiah(order.total_price)}
                          </span>

                          <button
                            type="button"
                            onClick={() =>
                              setExpandedOrderId(expanded ? null : order.id)
                            }
                            className="inline-flex items-center gap-1 rounded-xl border border-stone-300 px-3 py-1.5 text-xs font-semibold text-stone-700 hover:bg-stone-50"
                          >
                            <span>Detail</span>
                            {expanded ? (
                              <ChevronUp className="h-3.5 w-3.5" aria-hidden="true" />
                            ) : (
                              <ChevronDown className="h-3.5 w-3.5" aria-hidden="true" />
                            )}
                          </button>

                          {order.status !== 'VOID' && (
                            <button
                              type="button"
                              onClick={() => setVoidTarget(order)}
                              className="inline-flex items-center gap-1 rounded-xl border border-red-200 bg-red-50 px-3 py-1.5 text-xs font-bold text-red-700 hover:bg-red-100"
                            >
                              <Ban className="h-3.5 w-3.5" aria-hidden="true" />
                              <span>Void / Batalkan</span>
                            </button>
                          )}
                        </div>
                      </div>

                      {expanded && (
                        <div className="mt-3 border-t border-stone-100 pt-3 text-sm">
                          <p className="mb-2 text-xs text-stone-500">
                            Waktu lengkap: {formatWibDateTime(order.created_at)}
                          </p>
                          <ul className="space-y-1.5">
                            {order.items.map((item, idx) => (
                              <li
                                key={`${order.id}-${idx}`}
                                className="flex flex-wrap justify-between gap-2 text-stone-800"
                              >
                                <span>
                                  <strong className="tabular-nums">{item.qty}x</strong>{' '}
                                  {item.name}
                                  {item.note ? (
                                    <span className="ml-2 text-xs font-semibold text-amber-800">
                                      ({item.note})
                                    </span>
                                  ) : null}
                                </span>
                                <span className="font-semibold tabular-nums">
                                  {formatRupiah(item.price * item.qty)}
                                </span>
                              </li>
                            ))}
                          </ul>
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </section>
        )}

        {activeTab === 'menu' && (
          <section className="grid grid-cols-1 gap-6 lg:grid-cols-12" aria-label="Kelola menu">
            <form
              onSubmit={handleSaveMenu}
              className="h-fit space-y-4 rounded-2xl border border-[#E7DCC8] bg-white p-5 lg:col-span-4"
            >
              <h2 className="font-display text-lg font-bold text-stone-900">
                {editingId ? 'Edit Menu' : 'Tambah Menu Baru'}
              </h2>

              <div>
                <label
                  htmlFor="menu-name-input"
                  className="mb-1 block text-xs font-bold text-stone-700 uppercase"
                >
                  Nama Menu
                </label>
                <input
                  id="menu-name-input"
                  type="text"
                  required
                  value={menuName}
                  onChange={(e) => setMenuName(e.target.value)}
                  placeholder="Contoh: Es Kopi Susu"
                  className="w-full rounded-xl border border-stone-300 px-3.5 py-2.5 text-sm focus:border-amber-800 focus:outline-none focus:ring-2 focus:ring-amber-800/30"
                />
              </div>

              <div>
                <label
                  htmlFor="menu-price-input"
                  className="mb-1 block text-xs font-bold text-stone-700 uppercase"
                >
                  Harga (Rp)
                </label>
                <input
                  id="menu-price-input"
                  type="number"
                  min={0}
                  required
                  value={menuPrice}
                  onChange={(e) => setMenuPrice(e.target.value)}
                  placeholder="22000"
                  className="w-full rounded-xl border border-stone-300 px-3.5 py-2.5 text-sm tabular-nums focus:border-amber-800 focus:outline-none focus:ring-2 focus:ring-amber-800/30"
                />
              </div>

              <div>
                <label
                  htmlFor="menu-category-input"
                  className="mb-1 block text-xs font-bold text-stone-700 uppercase"
                >
                  Kategori
                </label>
                <input
                  id="menu-category-input"
                  type="text"
                  required
                  value={menuCategory}
                  onChange={(e) => setMenuCategory(e.target.value)}
                  placeholder="Minuman / Makanan"
                  className="w-full rounded-xl border border-stone-300 px-3.5 py-2.5 text-sm focus:border-amber-800 focus:outline-none focus:ring-2 focus:ring-amber-800/30"
                />
              </div>

              <div className="flex gap-2 pt-1">
                {editingId && (
                  <button
                    type="button"
                    onClick={resetMenuForm}
                    className="rounded-xl border border-stone-300 px-4 py-2.5 text-sm font-semibold text-stone-700 hover:bg-stone-50"
                  >
                    Batal
                  </button>
                )}
                <button
                  type="submit"
                  disabled={savingMenu}
                  className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-xl bg-amber-800 px-4 py-2.5 text-sm font-bold text-white hover:bg-amber-900 disabled:opacity-60"
                >
                  {savingMenu ? (
                    <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                  ) : (
                    <Plus className="h-4 w-4" aria-hidden="true" />
                  )}
                  <span>{editingId ? 'Simpan Perubahan' : 'Tambah Menu'}</span>
                </button>
              </div>
            </form>

            <div className="rounded-2xl border border-[#E7DCC8] bg-white p-5 lg:col-span-8">
              <div className="mb-4 flex items-center justify-between">
                <h2 className="font-display text-lg font-bold text-stone-900">
                  Daftar Menu ({products.length})
                </h2>
                <span className="text-xs text-stone-500">
                  Perubahan status langsung sinkron ke Kasir
                </span>
              </div>

              {loadingProducts ? (
                <div className="flex items-center justify-center py-12 text-sm text-stone-600">
                  <Loader2 className="mr-2 h-5 w-5 animate-spin text-amber-800" aria-hidden="true" />
                  Memuat menu...
                </div>
              ) : (
                <div className="divide-y divide-stone-200">
                  {products.map((product) => (
                    <div
                      key={product.id}
                      className="flex flex-wrap items-center justify-between gap-3 py-3.5"
                    >
                      <div>
                        <div className="flex items-center gap-2">
                          <span className="font-semibold text-stone-900">
                            {product.name}
                          </span>
                          <span className="rounded-md bg-amber-100 px-2 py-0.5 text-[11px] font-bold text-amber-900">
                            {product.category}
                          </span>
                        </div>
                        <div className="mt-0.5 text-sm font-bold text-amber-900 tabular-nums">
                          {formatRupiah(product.price)}
                        </div>
                      </div>

                      <div className="flex items-center gap-3">
                        <button
                          type="button"
                          role="switch"
                          aria-checked={product.is_available}
                          onClick={() => handleToggleAvailability(product)}
                          className={`inline-flex items-center gap-2 rounded-full px-3 py-1.5 text-xs font-bold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800 ${
                            product.is_available
                              ? 'bg-emerald-100 text-emerald-900'
                              : 'bg-stone-200 text-stone-700'
                          }`}
                        >
                          <span
                            className={`h-2.5 w-2.5 rounded-full ${
                              product.is_available ? 'bg-emerald-600' : 'bg-stone-500'
                            }`}
                          />
                          <span>{product.is_available ? 'Tersedia' : 'Habis'}</span>
                        </button>

                        <button
                          type="button"
                          onClick={() => startEditProduct(product)}
                          aria-label={`Edit ${product.name}`}
                          className="rounded-lg border border-stone-300 p-2 text-stone-700 hover:bg-stone-50"
                        >
                          <Edit3 className="h-4 w-4" aria-hidden="true" />
                        </button>

                        <button
                          type="button"
                          onClick={() => setDeleteTarget(product)}
                          aria-label={`Hapus ${product.name}`}
                          className="rounded-lg border border-red-200 p-2 text-red-700 hover:bg-red-50"
                        >
                          <Trash2 className="h-4 w-4" aria-hidden="true" />
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </section>
        )}
      </main>

      <ConfirmModal
        open={Boolean(voidTarget)}
        title={`Batalkan Transaksi ${voidTarget?.queue_number ?? ''}?`}
        description="Status pesanan akan diubah menjadi VOID dan tidak dihitung dalam laporan omzet."
        confirmLabel="Ya, Void Transaksi"
        loading={voiding}
        onConfirm={handleConfirmVoid}
        onCancel={() => setVoidTarget(null)}
      />

      <ConfirmModal
        open={Boolean(deleteTarget)}
        title={`Hapus Menu "${deleteTarget?.name ?? ''}"?`}
        description="Menu yang dihapus tidak akan tampil lagi di halaman Kasir."
        confirmLabel="Ya, Hapus Menu"
        loading={deletingMenu}
        onConfirm={handleConfirmDeleteMenu}
        onCancel={() => setDeleteTarget(null)}
      />
    </div>
  );
}

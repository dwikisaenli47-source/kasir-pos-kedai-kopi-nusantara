import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Banknote,
  Check,
  CheckCircle2,
  ClipboardCopy,
  Loader2,
  Minus,
  Plus,
  QrCode,
  RotateCcw,
  Search,
  ShoppingCart,
  Trash2,
  X,
} from 'lucide-react';
import { supabase } from '../lib/supabase';
import {
  buildReceiptText,
  formatRupiah,
  formatWibDateTime,
  formatWibTime,
  getWibDayRange,
  STORE_NAME,
} from '../lib/format';
import { useStaggerEntrance } from '../lib/motion';
import { LockButton } from '../components/LockButton';
import { ConfirmModal } from '../components/ConfirmModal';
import type { CartItem, Order, PaymentMethod, Product } from '../types';

export function KasirPage() {
  const [products, setProducts] = useState<Product[]>([]);
  const [readyOrders, setReadyOrders] = useState<Order[]>([]);
  const [loadingProducts, setLoadingProducts] = useState(true);
  const [selectedCategory, setSelectedCategory] = useState('Semua');
  const [searchQuery, setSearchQuery] = useState('');

  const [cart, setCart] = useState<CartItem[]>([]);
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>('TUNAI');
  const [cashInput, setCashInput] = useState('');
  const [submittingOrder, setSubmittingOrder] = useState(false);
  const [completingId, setCompletingId] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const [receiptOrder, setReceiptOrder] = useState<Order | null>(null);
  const [copiedReceipt, setCopiedReceipt] = useState(false);

  const [confirmResetOpen, setConfirmResetOpen] = useState(false);
  const [resettingQueue, setResettingQueue] = useState(false);
  const [toastMsg, setToastMsg] = useState<string | null>(null);

  const menuGridRef = useRef<HTMLDivElement>(null);

  const fetchProducts = useCallback(async () => {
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

  const fetchReadyOrders = useCallback(async () => {
    const { start, end } = getWibDayRange();
    const { data, error } = await supabase
      .from('orders')
      .select('*')
      .eq('status', 'READY')
      .gte('created_at', start)
      .lte('created_at', end)
      .order('created_at', { ascending: true });
    if (!error && data) {
      setReadyOrders(data as Order[]);
    }
  }, []);

  useEffect(() => {
    fetchProducts();
    fetchReadyOrders();

    const productChannel = supabase
      .channel('kasir-products-sync')
      .on(
        'postgres_changes',
        { event: '*', schema: 'public', table: 'products' },
        () => {
          fetchProducts();
        }
      )
      .subscribe();

    const orderChannel = supabase
      .channel('kasir-ready-orders-sync')
      .on(
        'postgres_changes',
        { event: '*', schema: 'public', table: 'orders' },
        () => {
          fetchReadyOrders();
        }
      )
      .subscribe();

    return () => {
      supabase.removeChannel(productChannel);
      supabase.removeChannel(orderChannel);
    };
  }, [fetchProducts, fetchReadyOrders]);

  useEffect(() => {
    if (!toastMsg) return;
    const id = window.setTimeout(() => setToastMsg(null), 3500);
    return () => window.clearTimeout(id);
  }, [toastMsg]);

  useStaggerEntrance(menuGridRef, '.menu-item-card', [loadingProducts]);

  const categories = useMemo(() => {
    const unique = Array.from(new Set(products.map((p) => p.category)));
    return ['Semua', ...unique];
  }, [products]);

  const filteredProducts = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return products.filter((p) => {
      const catOk = selectedCategory === 'Semua' || p.category === selectedCategory;
      const searchOk = !q || p.name.toLowerCase().includes(q);
      return catOk && searchOk;
    });
  }, [products, selectedCategory, searchQuery]);

  const totalPrice = useMemo(
    () => cart.reduce((sum, item) => sum + item.price * item.qty, 0),
    [cart]
  );

  const cashReceived = useMemo(() => {
    const digits = cashInput.replace(/[^\d]/g, '');
    return digits ? Number.parseInt(digits, 10) : 0;
  }, [cashInput]);

  const changeAmount = paymentMethod === 'TUNAI' ? cashReceived - totalPrice : 0;
  const canPay =
    cart.length > 0 &&
    !submittingOrder &&
    (paymentMethod === 'QRIS' || cashReceived >= totalPrice);

  const addToCart = (product: Product) => {
    if (!product.is_available) return;
    setErrorMsg(null);
    setCart((prev) => {
      const existing = prev.find((c) => c.product_id === product.id);
      if (existing) {
        return prev.map((c) =>
          c.product_id === product.id ? { ...c, qty: c.qty + 1 } : c
        );
      }
      return [
        ...prev,
        {
          product_id: product.id,
          name: product.name,
          price: product.price,
          qty: 1,
          note: '',
        },
      ];
    });
  };

  const updateCartQty = (productId: string, delta: number) => {
    setCart((prev) =>
      prev
        .map((c) =>
          c.product_id === productId ? { ...c, qty: c.qty + delta } : c
        )
        .filter((c) => c.qty > 0)
    );
  };

  const updateCartNote = (productId: string, note: string) => {
    setCart((prev) =>
      prev.map((c) => (c.product_id === productId ? { ...c, note } : c))
    );
  };

  const handleCheckout = async () => {
    if (!canPay) return;
    setErrorMsg(null);
    setSubmittingOrder(true);
    try {
      const payloadItems = cart.map((item) => ({
        product_id: item.product_id,
        name: item.name,
        price: item.price,
        qty: item.qty,
        note: item.note?.trim() || '',
      }));

      const { data, error } = await supabase.rpc('create_order_with_queue', {
        p_items: payloadItems,
        p_total_price: totalPrice,
        p_payment_method: paymentMethod,
        p_cash_received: paymentMethod === 'TUNAI' ? cashReceived : null,
        p_change_amount: paymentMethod === 'TUNAI' ? changeAmount : null,
      });

      if (error) throw error;
      setReceiptOrder(data as Order);
      setCopiedReceipt(false);
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : 'Gagal memproses transaksi.'
      );
    } finally {
      setSubmittingOrder(false);
    }
  };

  const handleNewOrder = () => {
    setReceiptOrder(null);
    setCart([]);
    setCashInput('');
    setPaymentMethod('TUNAI');
    setCopiedReceipt(false);
  };

  const handleCopyReceipt = async () => {
    if (!receiptOrder) return;
    try {
      await navigator.clipboard.writeText(buildReceiptText(receiptOrder));
      setCopiedReceipt(true);
      window.setTimeout(() => setCopiedReceipt(false), 2500);
    } catch {
      setErrorMsg('Gagal menyalin struk ke clipboard.');
    }
  };

  const handleCompleteOrder = async (orderId: string) => {
    setCompletingId(orderId);
    setErrorMsg(null);
    try {
      const { error } = await supabase
        .from('orders')
        .update({ status: 'COMPLETED' })
        .eq('id', orderId);
      if (error) throw error;
      setReadyOrders((prev) => prev.filter((o) => o.id !== orderId));
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : 'Gagal menandai pesanan selesai.'
      );
    } finally {
      setCompletingId(null);
    }
  };

  const handleResetQueue = async () => {
    setResettingQueue(true);
    setErrorMsg(null);
    try {
      const { error } = await supabase.rpc('reset_queue_counter');
      if (error) throw error;
      setConfirmResetOpen(false);
      setToastMsg('Nomor antrean berhasil direset ke A-01 untuk pesanan berikutnya.');
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : 'Gagal mereset nomor antrean.'
      );
    } finally {
      setResettingQueue(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#FFFBF2] text-stone-900">
      <header className="sticky top-0 z-30 border-b border-[#E7DCC8] bg-[#FFFBF2]/95 backdrop-blur-xs">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 px-4 py-3 sm:px-6">
          <div>
            <h1 className="font-display text-xl font-extrabold text-stone-900">
              {STORE_NAME} — Kasir
            </h1>
            <p className="text-xs font-medium text-stone-600">
              Input pesanan, pembayaran, dan penyerahan antrean
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => setConfirmResetOpen(true)}
              className="inline-flex items-center gap-1.5 rounded-xl border border-amber-300 bg-white px-3.5 py-2 text-sm font-semibold text-amber-900 transition hover:bg-amber-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800"
            >
              <RotateCcw className="h-4 w-4" aria-hidden="true" />
              <span>Reset Antrean</span>
            </button>
            <LockButton variant="light" />
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-7xl space-y-5 px-4 py-5 sm:px-6">
        {errorMsg && (
          <div
            role="alert"
            className="flex items-center justify-between gap-3 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm font-medium text-red-800"
          >
            <span>{errorMsg}</span>
            <button
              type="button"
              onClick={() => setErrorMsg(null)}
              aria-label="Tutup pesan error"
              className="rounded-lg p-1 text-red-700 hover:bg-red-100"
            >
              <X className="h-4 w-4" aria-hidden="true" />
            </button>
          </div>
        )}

        {toastMsg && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-semibold text-emerald-900">
            {toastMsg}
          </div>
        )}

        <section
          aria-label="Pesanan siap diambil"
          className="rounded-2xl border border-emerald-200 bg-emerald-50/70 p-4"
        >
          <div className="mb-3 flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <CheckCircle2 className="h-5 w-5 text-emerald-700" aria-hidden="true" />
              <h2 className="font-display text-base font-bold text-emerald-950">
                Pesanan Siap Diambil ({readyOrders.length})
              </h2>
            </div>
            <span className="text-xs font-medium text-emerald-800">
              Update realtime dari dapur
            </span>
          </div>

          {readyOrders.length === 0 ? (
            <p className="text-sm text-emerald-900/75">
              Belum ada pesanan berstatus siap diambil saat ini.
            </p>
          ) : (
            <div className="flex gap-3 overflow-x-auto pb-1">
              {readyOrders.map((order) => (
                <div
                  key={order.id}
                  className="flex min-w-56 shrink-0 items-center justify-between gap-3 rounded-xl border border-emerald-300 bg-white px-3.5 py-2.5 shadow-2xs"
                >
                  <div>
                    <div className="font-display text-lg font-extrabold text-emerald-800 tabular-nums">
                      {order.queue_number}
                    </div>
                    <div className="text-xs text-stone-600 tabular-nums">
                      {formatWibTime(order.created_at)} WIB • {order.items.length} item
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={() => handleCompleteOrder(order.id)}
                    disabled={completingId === order.id}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-700 px-3 py-2 text-xs font-bold text-white transition hover:bg-emerald-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-700 disabled:opacity-60"
                  >
                    {completingId === order.id ? (
                      <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
                    ) : (
                      <Check className="h-3.5 w-3.5" aria-hidden="true" />
                    )}
                    <span>Sudah Diambil</span>
                  </button>
                </div>
              ))}
            </div>
          )}
        </section>

        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <section className="space-y-4 lg:col-span-7" aria-label="Daftar menu">
            <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
              <div className="flex flex-wrap gap-1.5" role="tablist" aria-label="Filter kategori menu">
                {categories.map((cat) => {
                  const active = selectedCategory === cat;
                  return (
                    <button
                      key={cat}
                      type="button"
                      role="tab"
                      aria-selected={active}
                      onClick={() => setSelectedCategory(cat)}
                      className={`rounded-xl px-3.5 py-2 text-sm font-semibold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800 ${
                        active
                          ? 'bg-amber-800 text-white shadow-2xs'
                          : 'border border-[#E7DCC8] bg-white text-stone-700 hover:bg-amber-50'
                      }`}
                    >
                      {cat}
                    </button>
                  );
                })}
              </div>

              <div className="relative w-full sm:w-64">
                <Search
                  className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-stone-400"
                  aria-hidden="true"
                />
                <input
                  type="search"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder="Cari menu..."
                  aria-label="Cari menu"
                  className="w-full rounded-xl border border-[#E7DCC8] bg-white py-2 pl-9 pr-3 text-sm text-stone-900 placeholder:text-stone-400 focus:border-amber-800 focus:outline-none focus:ring-2 focus:ring-amber-800/30"
                />
              </div>
            </div>

            {loadingProducts ? (
              <div className="flex items-center justify-center rounded-2xl border border-[#E7DCC8] bg-white py-16 text-sm text-stone-600">
                <Loader2 className="mr-2 h-5 w-5 animate-spin text-amber-800" aria-hidden="true" />
                Memuat daftar menu...
              </div>
            ) : filteredProducts.length === 0 ? (
              <div className="rounded-2xl border border-[#E7DCC8] bg-white p-10 text-center text-sm text-stone-600">
                Menu tidak ditemukan untuk pencarian ini.
              </div>
            ) : (
              <div
                ref={menuGridRef}
                className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3"
              >
                {filteredProducts.map((product) => {
                  const inCartQty =
                    cart.find((c) => c.product_id === product.id)?.qty ?? 0;
                  return (
                    <button
                      key={product.id}
                      type="button"
                      disabled={!product.is_available}
                      onClick={() => addToCart(product)}
                      className={`menu-item-card flex flex-col justify-between rounded-2xl border p-4 text-left transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800 ${
                        product.is_available
                          ? 'border-[#E7DCC8] bg-white hover:border-amber-700 hover:shadow-sm active:scale-[0.99]'
                          : 'border-stone-200 bg-stone-100/80 opacity-55'
                      }`}
                    >
                      <div className="flex items-start justify-between gap-2">
                        <span className="rounded-md bg-amber-100/80 px-2 py-0.5 text-[11px] font-bold text-amber-900">
                          {product.category}
                        </span>
                        {!product.is_available ? (
                          <span className="rounded-md bg-red-100 px-2 py-0.5 text-[11px] font-bold text-red-800">
                            Habis
                          </span>
                        ) : (
                          inCartQty > 0 && (
                            <span className="rounded-md bg-amber-800 px-2 py-0.5 text-xs font-bold text-white tabular-nums">
                              {inCartQty}x
                            </span>
                          )
                        )}
                      </div>

                      <div className="mt-3">
                        <div className="font-display text-base font-bold text-stone-900">
                          {product.name}
                        </div>
                        <div className="mt-1 text-sm font-bold text-amber-900 tabular-nums">
                          {formatRupiah(product.price)}
                        </div>
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </section>

          <aside className="lg:col-span-5" aria-label="Keranjang dan pembayaran">
            <div className="sticky top-20 rounded-2xl border border-[#E7DCC8] bg-white p-5 shadow-xs">
              <div className="flex items-center justify-between border-b border-stone-200 pb-3.5">
                <div className="flex items-center gap-2">
                  <ShoppingCart className="h-5 w-5 text-amber-800" aria-hidden="true" />
                  <h2 className="font-display text-lg font-bold text-stone-900">
                    Keranjang Pesanan
                  </h2>
                </div>
                {cart.length > 0 && (
                  <button
                    type="button"
                    onClick={() => setCart([])}
                    className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-xs font-semibold text-red-700 hover:bg-red-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-red-600"
                  >
                    <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Kosongkan</span>
                  </button>
                )}
              </div>

              {cart.length === 0 ? (
                <div className="py-12 text-center text-sm text-stone-500">
                  Klik menu di sebelah kiri untuk menambahkan pesanan.
                </div>
              ) : (
                <div className="mt-4 max-h-80 space-y-3 overflow-y-auto pr-1" data-lenis-prevent>
                  {cart.map((item) => (
                    <div
                      key={item.product_id}
                      className="rounded-xl border border-stone-200 bg-stone-50/60 p-3"
                    >
                      <div className="flex items-start justify-between gap-2">
                        <div>
                          <div className="font-semibold text-stone-900">
                            {item.name}
                          </div>
                          <div className="text-xs font-semibold text-amber-900 tabular-nums">
                            {formatRupiah(item.price * item.qty)}
                          </div>
                        </div>

                        <div className="flex items-center gap-1.5">
                          <button
                            type="button"
                            onClick={() => updateCartQty(item.product_id, -1)}
                            aria-label={`Kurangi ${item.name}`}
                            className="flex h-8 w-8 items-center justify-center rounded-lg border border-stone-300 bg-white text-stone-700 hover:bg-stone-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800"
                          >
                            <Minus className="h-3.5 w-3.5" aria-hidden="true" />
                          </button>
                          <span className="w-7 text-center text-sm font-bold tabular-nums">
                            {item.qty}
                          </span>
                          <button
                            type="button"
                            onClick={() => updateCartQty(item.product_id, 1)}
                            aria-label={`Tambah ${item.name}`}
                            className="flex h-8 w-8 items-center justify-center rounded-lg border border-stone-300 bg-white text-stone-700 hover:bg-stone-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800"
                          >
                            <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                          </button>
                        </div>
                      </div>

                      <input
                        type="text"
                        value={item.note ?? ''}
                        onChange={(e) => updateCartNote(item.product_id, e.target.value)}
                        placeholder="Catatan opsional (mis. less ice, pedas)"
                        aria-label={`Catatan untuk ${item.name}`}
                        className="mt-2.5 w-full rounded-lg border border-stone-200 bg-white px-2.5 py-1.5 text-xs text-stone-800 placeholder:text-stone-400 focus:border-amber-800 focus:outline-none focus:ring-2 focus:ring-amber-800/30"
                      />
                    </div>
                  ))}
                </div>
              )}

              <div className="mt-5 space-y-4 border-t border-stone-200 pt-4">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-semibold text-stone-600">
                    Total Tagihan
                  </span>
                  <span className="font-display text-2xl font-extrabold text-stone-900 tabular-nums">
                    {formatRupiah(totalPrice)}
                  </span>
                </div>

                <div>
                  <span className="mb-2 block text-xs font-bold tracking-wide text-stone-600 uppercase">
                    Metode Pembayaran
                  </span>
                  <div className="grid grid-cols-2 gap-2.5">
                    <button
                      type="button"
                      onClick={() => setPaymentMethod('TUNAI')}
                      className={`flex items-center justify-center gap-2 rounded-xl border px-3 py-2.5 text-sm font-bold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800 ${
                        paymentMethod === 'TUNAI'
                          ? 'border-amber-800 bg-amber-800 text-white'
                          : 'border-stone-300 bg-white text-stone-800 hover:bg-stone-50'
                      }`}
                    >
                      <Banknote className="h-4 w-4" aria-hidden="true" />
                      <span>Tunai</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => setPaymentMethod('QRIS')}
                      className={`flex items-center justify-center gap-2 rounded-xl border px-3 py-2.5 text-sm font-bold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800 ${
                        paymentMethod === 'QRIS'
                          ? 'border-amber-800 bg-amber-800 text-white'
                          : 'border-stone-300 bg-white text-stone-800 hover:bg-stone-50'
                      }`}
                    >
                      <QrCode className="h-4 w-4" aria-hidden="true" />
                      <span>QRIS</span>
                    </button>
                  </div>
                </div>

                {paymentMethod === 'TUNAI' && (
                  <div className="space-y-2.5 rounded-xl border border-amber-200 bg-amber-50/60 p-3.5">
                    <label
                      htmlFor="cash-received-input"
                      className="block text-xs font-bold tracking-wide text-amber-950 uppercase"
                    >
                      Uang Diterima
                    </label>
                    <input
                      id="cash-received-input"
                      type="number"
                      min={0}
                      inputMode="numeric"
                      value={cashInput}
                      onChange={(e) => setCashInput(e.target.value)}
                      placeholder="0"
                      className="w-full rounded-xl border border-amber-300 bg-white px-3.5 py-2.5 text-base font-bold text-stone-900 tabular-nums focus:border-amber-800 focus:outline-none focus:ring-2 focus:ring-amber-800/30"
                    />
                    <div className="flex flex-wrap gap-2">
                      <button
                        type="button"
                        disabled={totalPrice === 0}
                        onClick={() => setCashInput(String(totalPrice))}
                        className="rounded-lg border border-amber-300 bg-white px-2.5 py-1.5 text-xs font-bold text-amber-900 hover:bg-amber-100 disabled:opacity-50"
                      >
                        Uang Pas
                      </button>
                      <button
                        type="button"
                        onClick={() => setCashInput('50000')}
                        className="rounded-lg border border-amber-300 bg-white px-2.5 py-1.5 text-xs font-bold text-amber-900 tabular-nums hover:bg-amber-100"
                      >
                        Rp 50.000
                      </button>
                      <button
                        type="button"
                        onClick={() => setCashInput('100000')}
                        className="rounded-lg border border-amber-300 bg-white px-2.5 py-1.5 text-xs font-bold text-amber-900 tabular-nums hover:bg-amber-100"
                      >
                        Rp 100.000
                      </button>
                    </div>
                    <div className="flex items-center justify-between border-t border-amber-200 pt-2 text-sm">
                      <span className="font-semibold text-stone-700">Kembalian</span>
                      <span
                        className={`font-display text-base font-extrabold tabular-nums ${
                          cashReceived >= totalPrice
                            ? 'text-emerald-800'
                            : 'text-red-700'
                        }`}
                      >
                        {cashReceived >= totalPrice
                          ? formatRupiah(changeAmount)
                          : `Kurang ${formatRupiah(totalPrice - cashReceived)}`}
                      </span>
                    </div>
                  </div>
                )}

                <button
                  type="button"
                  disabled={!canPay}
                  onClick={handleCheckout}
                  className="flex w-full items-center justify-center gap-2 rounded-xl bg-amber-800 px-5 py-3.5 text-base font-bold text-white shadow-sm transition hover:bg-amber-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800 focus-visible:ring-offset-2 disabled:bg-stone-300 disabled:text-stone-500"
                >
                  {submittingOrder && (
                    <Loader2 className="h-5 w-5 animate-spin" aria-hidden="true" />
                  )}
                  <span>Bayar &amp; Proses</span>
                </button>
              </div>
            </div>
          </aside>
        </div>
      </main>

      {receiptOrder && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-stone-950/65 p-4 backdrop-blur-xs"
          role="dialog"
          aria-modal="true"
          aria-labelledby="receipt-modal-title"
          data-lenis-prevent
        >
          <div className="w-full max-w-md rounded-2xl border border-stone-200 bg-white p-6 text-stone-900 shadow-2xl">
            <div className="text-center">
              <div className="mx-auto mb-2 flex h-11 w-11 items-center justify-center rounded-full bg-emerald-100 text-emerald-700">
                <CheckCircle2 className="h-6 w-6" aria-hidden="true" />
              </div>
              <p className="text-xs font-bold tracking-wider text-stone-500 uppercase">
                {STORE_NAME}
              </p>
              <h2
                id="receipt-modal-title"
                className="mt-1 font-display text-4xl font-extrabold text-amber-900 tabular-nums"
              >
                {receiptOrder.queue_number}
              </h2>
              <p className="mt-1 text-xs font-medium text-stone-600 tabular-nums">
                {formatWibDateTime(receiptOrder.created_at)}
              </p>
            </div>

            <div className="my-5 max-h-56 space-y-2 overflow-y-auto border-y border-dashed border-stone-300 py-4 text-sm">
              {receiptOrder.items.map((item, idx) => (
                <div key={`${item.product_id}-${idx}`}>
                  <div className="flex justify-between gap-2 font-medium">
                    <span>
                      <strong className="tabular-nums">{item.qty}x</strong> {item.name}
                    </span>
                    <span className="shrink-0 font-semibold tabular-nums">
                      {formatRupiah(item.price * item.qty)}
                    </span>
                  </div>
                  {item.note && (
                    <p className="pl-5 text-xs text-amber-800">Catatan: {item.note}</p>
                  )}
                </div>
              ))}
            </div>

            <div className="space-y-1.5 text-sm">
              <div className="flex justify-between">
                <span className="text-stone-600">Metode Bayar</span>
                <span className="font-bold">{receiptOrder.payment_method}</span>
              </div>
              <div className="flex justify-between text-base font-extrabold">
                <span>Total</span>
                <span className="tabular-nums">
                  {formatRupiah(receiptOrder.total_price)}
                </span>
              </div>
              {receiptOrder.payment_method === 'TUNAI' &&
                receiptOrder.cash_received !== null && (
                  <>
                    <div className="flex justify-between text-stone-600">
                      <span>Uang Diterima</span>
                      <span className="tabular-nums">
                        {formatRupiah(receiptOrder.cash_received)}
                      </span>
                    </div>
                    <div className="flex justify-between font-bold text-emerald-800">
                      <span>Kembalian</span>
                      <span className="tabular-nums">
                        {formatRupiah(receiptOrder.change_amount ?? 0)}
                      </span>
                    </div>
                  </>
                )}
            </div>

            <div className="mt-6 grid grid-cols-2 gap-2.5">
              <button
                type="button"
                onClick={handleCopyReceipt}
                className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-stone-300 bg-white px-4 py-2.5 text-sm font-semibold text-stone-800 transition hover:bg-stone-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800"
              >
                {copiedReceipt ? (
                  <>
                    <Check className="h-4 w-4 text-emerald-700" aria-hidden="true" />
                    <span>Tersalin!</span>
                  </>
                ) : (
                  <>
                    <ClipboardCopy className="h-4 w-4" aria-hidden="true" />
                    <span>Salin Teks Struk</span>
                  </>
                )}
              </button>
              <button
                type="button"
                onClick={handleNewOrder}
                className="inline-flex items-center justify-center rounded-xl bg-amber-800 px-4 py-2.5 text-sm font-bold text-white transition hover:bg-amber-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800"
              >
                Pesanan Baru
              </button>
            </div>
          </div>
        </div>
      )}

      <ConfirmModal
        open={confirmResetOpen}
        title="Reset Nomor Antrean?"
        description="Yakin reset nomor antrean ke A-01? Pesanan baru setelah ini akan dimulai kembali dari A-01."
        confirmLabel="Ya, Reset ke A-01"
        destructive={false}
        loading={resettingQueue}
        onConfirm={handleResetQueue}
        onCancel={() => setConfirmResetOpen(false)}
      />
    </div>
  );
}

import { useCallback, useEffect, useRef, useState } from 'react';
import {
  CheckCircle2,
  ChefHat,
  Clock,
  Loader2,
  RefreshCw,
  Smartphone,
  Undo2,
} from 'lucide-react';
import { supabase } from '../lib/supabase';
import { formatWibTime, getWibDayRange } from '../lib/format';
import { LockButton } from '../components/LockButton';
import type { Order } from '../types';

interface UndoToastState {
  orderId: string;
  queueNumber: string;
  secondsLeft: number;
}

export function DapurPage() {
  const [orders, setOrders] = useState<Order[]>([]);
  const [loading, setLoading] = useState(true);
  const [syncing, setSyncing] = useState(false);
  const [updatingId, setUpdatingId] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [wakeLockActive, setWakeLockActive] = useState(false);
  const [undoToast, setUndoToast] = useState<UndoToastState | null>(null);

  const wakeLockRef = useRef<WakeLockSentinel | null>(null);

  const fetchPreparingOrders = useCallback(async (isManual = false) => {
    if (isManual) setSyncing(true);
    const { start, end } = getWibDayRange();
    const { data, error } = await supabase
      .from('orders')
      .select('*')
      .eq('status', 'PREPARING')
      .gte('created_at', start)
      .lte('created_at', end)
      .order('created_at', { ascending: true });

    if (error) {
      setErrorMsg(`Gagal memuat antrean dapur: ${error.message}`);
    } else {
      setErrorMsg(null);
      setOrders((data as Order[]) ?? []);
    }
    setLoading(false);
    setSyncing(false);
  }, []);

  useEffect(() => {
    fetchPreparingOrders();

    const channel = supabase
      .channel('dapur-orders-sync')
      .on(
        'postgres_changes',
        { event: '*', schema: 'public', table: 'orders' },
        () => {
          fetchPreparingOrders();
        }
      )
      .subscribe();

    return () => {
      supabase.removeChannel(channel);
    };
  }, [fetchPreparingOrders]);

  useEffect(() => {
    let mounted = true;

    const requestWakeLock = async () => {
      if (!('wakeLock' in navigator)) return;
      try {
        const sentinel = await navigator.wakeLock.request('screen');
        if (!mounted) {
          await sentinel.release();
          return;
        }
        wakeLockRef.current = sentinel;
        setWakeLockActive(true);
        sentinel.addEventListener('release', () => {
          if (mounted) setWakeLockActive(false);
        });
      } catch {
        if (mounted) setWakeLockActive(false);
      }
    };

    requestWakeLock();

    const handleVisibility = () => {
      if (document.visibilityState === 'visible') {
        requestWakeLock();
      }
    };
    document.addEventListener('visibilitychange', handleVisibility);

    return () => {
      mounted = false;
      document.removeEventListener('visibilitychange', handleVisibility);
      wakeLockRef.current?.release().catch(() => {});
      wakeLockRef.current = null;
    };
  }, []);

  useEffect(() => {
    if (!undoToast) return;
    const timer = window.setInterval(() => {
      setUndoToast((prev) => {
        if (!prev) return null;
        if (prev.secondsLeft <= 1) return null;
        return { ...prev, secondsLeft: prev.secondsLeft - 1 };
      });
    }, 1000);
    return () => window.clearInterval(timer);
  }, [undoToast !== null]);

  const handleMarkReady = async (order: Order) => {
    setUpdatingId(order.id);
    setErrorMsg(null);
    try {
      const { error } = await supabase
        .from('orders')
        .update({ status: 'READY' })
        .eq('id', order.id)
        .eq('status', 'PREPARING');
      if (error) throw error;

      setOrders((prev) => prev.filter((o) => o.id !== order.id));
      setUndoToast({
        orderId: order.id,
        queueNumber: order.queue_number,
        secondsLeft: 5,
      });
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : 'Gagal memperbarui status pesanan.'
      );
    } finally {
      setUpdatingId(null);
    }
  };

  const handleUndoReady = async () => {
    if (!undoToast) return;
    const target = undoToast;
    setUndoToast(null);
    setErrorMsg(null);
    try {
      const { error } = await supabase
        .from('orders')
        .update({ status: 'PREPARING' })
        .eq('id', target.orderId)
        .eq('status', 'READY');
      if (error) throw error;
      await fetchPreparingOrders();
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : 'Gagal membatalkan status siap ambil.'
      );
    }
  };

  return (
    <div className="min-h-screen bg-[#0C0A09] text-stone-100">
      <header className="sticky top-0 z-30 border-b border-stone-800 bg-[#0C0A09]/95 backdrop-blur-xs">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 px-4 py-3 sm:px-6">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-amber-500/20 text-amber-400">
              <ChefHat className="h-5 w-5" aria-hidden="true" />
            </div>
            <div>
              <h1 className="font-display text-xl font-extrabold text-white">
                Tablet Dapur (KDS)
              </h1>
              <p className="text-xs font-medium text-stone-400">
                Antrean masak aktif:{' '}
                <strong className="text-amber-400 tabular-nums">{orders.length}</strong>{' '}
                pesanan
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <span
              className={`inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-semibold ${
                wakeLockActive
                  ? 'border-emerald-800 bg-emerald-950/70 text-emerald-300'
                  : 'border-stone-700 bg-stone-900 text-stone-400'
              }`}
            >
              <Smartphone className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{wakeLockActive ? 'Layar Tetap Aktif' : 'Wake Lock Siaga'}</span>
            </span>

            <button
              type="button"
              onClick={() => fetchPreparingOrders(true)}
              disabled={syncing}
              aria-label="Sinkronkan antrean dapur"
              className="inline-flex items-center gap-1.5 rounded-xl border border-stone-700 bg-stone-900 px-3 py-2 text-xs font-semibold text-stone-200 transition hover:bg-stone-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-500 disabled:opacity-60"
            >
              <RefreshCw
                className={`h-3.5 w-3.5 ${syncing ? 'animate-spin' : ''}`}
                aria-hidden="true"
              />
              <span>Sinkronkan</span>
            </button>

            <LockButton variant="dark" />
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-7xl px-4 py-6 pb-24 sm:px-6">
        {errorMsg && (
          <div
            role="alert"
            className="mb-5 rounded-xl border border-red-800 bg-red-950/70 px-4 py-3 text-sm font-medium text-red-200"
          >
            {errorMsg}
          </div>
        )}

        {loading ? (
          <div className="flex items-center justify-center py-24 text-stone-400">
            <Loader2 className="mr-2.5 h-6 w-6 animate-spin text-amber-400" aria-hidden="true" />
            <span>Memuat pesanan dapur...</span>
          </div>
        ) : orders.length === 0 ? (
          <div className="flex flex-col items-center justify-center rounded-2xl border border-stone-800 bg-[#1C1917] px-6 py-20 text-center">
            <CheckCircle2 className="h-12 w-12 text-emerald-400" aria-hidden="true" />
            <h2 className="mt-4 font-display text-xl font-bold text-white">
              Semua Pesanan Sudah Selesai
            </h2>
            <p className="mt-1 text-sm text-stone-400">
              Pesanan baru dari kasir akan langsung muncul di layar ini secara otomatis.
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
            {orders.map((order) => (
              <article
                key={order.id}
                className="flex flex-col justify-between rounded-2xl border border-stone-700 bg-[#1C1917] p-5 shadow-lg"
              >
                <div>
                  <div className="flex items-baseline justify-between border-b border-stone-800 pb-3">
                    <span className="font-display text-4xl font-extrabold tracking-tight text-amber-400 tabular-nums">
                      {order.queue_number}
                    </span>
                    <span className="inline-flex items-center gap-1 text-sm font-semibold text-stone-400 tabular-nums">
                      <Clock className="h-4 w-4" aria-hidden="true" />
                      {formatWibTime(order.created_at)} WIB
                    </span>
                  </div>

                  <ul className="mt-4 space-y-3">
                    {order.items.map((item, idx) => (
                      <li
                        key={`${order.id}-${item.product_id}-${idx}`}
                        className="rounded-xl bg-stone-900/80 p-3"
                      >
                        <div className="flex items-start gap-2.5 text-base font-bold text-white">
                          <span className="rounded-lg bg-amber-500 px-2 py-0.5 text-sm font-extrabold text-stone-950 tabular-nums">
                            {item.qty}x
                          </span>
                          <span className="leading-snug">{item.name}</span>
                        </div>

                        {item.note && item.note.trim() && (
                          <div className="mt-2 inline-block rounded-lg border border-amber-400/60 bg-amber-400/20 px-2.5 py-1 text-sm font-bold text-amber-200">
                            Catatan: {item.note.trim()}
                          </div>
                        )}
                      </li>
                    ))}
                  </ul>
                </div>

                <button
                  type="button"
                  disabled={updatingId === order.id}
                  onClick={() => handleMarkReady(order)}
                  className="mt-5 flex min-h-14 w-full items-center justify-center gap-2 rounded-xl bg-emerald-600 px-4 py-3.5 text-base font-extrabold text-white transition hover:bg-emerald-500 active:scale-[0.99] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-400 disabled:opacity-60"
                >
                  {updatingId === order.id ? (
                    <Loader2 className="h-5 w-5 animate-spin" aria-hidden="true" />
                  ) : (
                    <CheckCircle2 className="h-5 w-5" aria-hidden="true" />
                  )}
                  <span>Siap Diambil</span>
                </button>
              </article>
            ))}
          </div>
        )}
      </main>

      {undoToast && (
        <div
          role="status"
          aria-live="polite"
          className="fixed bottom-5 left-1/2 z-40 flex w-[calc(100%-2rem)] max-w-md -translate-x-1/2 items-center justify-between gap-3 rounded-2xl border border-stone-700 bg-stone-900 px-4 py-3.5 text-white shadow-2xl"
        >
          <span className="text-sm font-semibold">
            Antrean <strong className="text-emerald-400">{undoToast.queueNumber}</strong>{' '}
            ditandai Siap Diambil
          </span>
          <button
            type="button"
            onClick={handleUndoReady}
            className="inline-flex shrink-0 items-center gap-1.5 rounded-xl bg-amber-500 px-3.5 py-2 text-xs font-extrabold text-stone-950 transition hover:bg-amber-400 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-300 tabular-nums"
          >
            <Undo2 className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Urungkan ({undoToast.secondsLeft}d)</span>
          </button>
        </div>
      )}
    </div>
  );
}

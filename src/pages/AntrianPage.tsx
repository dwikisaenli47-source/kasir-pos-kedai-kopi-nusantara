import { useCallback, useEffect, useRef, useState } from 'react';
import gsap from 'gsap';
import { BellRing, Clock } from 'lucide-react';
import { supabase } from '../lib/supabase';
import { getWibDayRange, STORE_NAME } from '../lib/format';
import { LockButton } from '../components/LockButton';
import type { OrderStatus } from '../types';

interface QueueDisplayRow {
  id: string;
  queue_number: string;
  status: OrderStatus;
  created_at: string;
}

export function AntrianPage() {
  const [preparing, setPreparing] = useState<QueueDisplayRow[]>([]);
  const [ready, setReady] = useState<QueueDisplayRow[]>([]);
  const [clockText, setClockText] = useState('');
  const [pulseIds, setPulseIds] = useState<string[]>([]);

  const prevReadyIdsRef = useRef<Set<string>>(new Set());
  const initializedRef = useRef(false);
  const readyGridRef = useRef<HTMLDivElement>(null);

  const fetchQueues = useCallback(async () => {
    const { start, end } = getWibDayRange();
    const { data, error } = await supabase
      .from('orders')
      .select('id, queue_number, status, created_at')
      .in('status', ['PREPARING', 'READY'])
      .gte('created_at', start)
      .lte('created_at', end)
      .order('created_at', { ascending: true });

    if (error || !data) return;

    const rows = data as QueueDisplayRow[];
    const nextPreparing = rows.filter((r) => r.status === 'PREPARING');
    const nextReady = rows.filter((r) => r.status === 'READY');

    if (initializedRef.current) {
      const newlyEntered = nextReady
        .filter((r) => !prevReadyIdsRef.current.has(r.id))
        .map((r) => r.id);
      if (newlyEntered.length > 0) {
        setPulseIds(newlyEntered);
      }
    } else {
      initializedRef.current = true;
    }

    prevReadyIdsRef.current = new Set(nextReady.map((r) => r.id));
    setPreparing(nextPreparing);
    setReady(nextReady);
  }, []);

  useEffect(() => {
    fetchQueues();

    const channel = supabase
      .channel('antrian-display-sync')
      .on(
        'postgres_changes',
        { event: '*', schema: 'public', table: 'orders' },
        () => {
          fetchQueues();
        }
      )
      .subscribe();

    return () => {
      supabase.removeChannel(channel);
    };
  }, [fetchQueues]);

  useEffect(() => {
    const updateClock = () => {
      setClockText(
        new Intl.DateTimeFormat('id-ID', {
          timeZone: 'Asia/Jakarta',
          hour: '2-digit',
          minute: '2-digit',
          second: '2-digit',
          hour12: false,
        }).format(new Date())
      );
    };
    updateClock();
    const id = window.setInterval(updateClock, 1000);
    return () => window.clearInterval(id);
  }, []);

  useEffect(() => {
    if (pulseIds.length === 0 || !readyGridRef.current) return;
    const mm = gsap.matchMedia();
    const ctx = gsap.context(() => {
      mm.add('(prefers-reduced-motion: no-preference)', () => {
        for (const id of pulseIds) {
          const el = readyGridRef.current?.querySelector(`[data-queue-id="${id}"]`);
          if (!el) continue;
          gsap.fromTo(
            el,
            { scale: 0.9, boxShadow: '0 0 0 0 rgba(16, 185, 129, 0.85)' },
            {
              scale: 1.04,
              boxShadow: '0 0 0 18px rgba(16, 185, 129, 0)',
              duration: 0.7,
              repeat: 2,
              yoyo: true,
              ease: 'power2.out',
              clearProps: 'transform,boxShadow',
            }
          );
        }
      });
    }, readyGridRef);

    const timer = window.setTimeout(() => setPulseIds([]), 2600);
    return () => {
      window.clearTimeout(timer);
      ctx.revert();
      mm.revert();
    };
  }, [pulseIds]);

  return (
    <div className="flex h-screen flex-col overflow-hidden bg-[#0C0A09] text-stone-50">
      <header className="flex shrink-0 items-center justify-between border-b border-stone-800 px-6 py-4">
        <div className="flex items-center gap-3">
          <span className="h-3 w-3 rounded-full bg-emerald-400" aria-hidden="true" />
          <h1 className="font-display text-2xl font-extrabold tracking-tight text-white">
            {STORE_NAME} — Status Antrean
          </h1>
        </div>

        <div className="flex items-center gap-4">
          <div className="font-display text-2xl font-bold text-amber-300 tabular-nums">
            {clockText} <span className="text-sm font-semibold text-stone-400">WIB</span>
          </div>
          <LockButton variant="subtle" />
        </div>
      </header>

      <main className="grid min-h-0 flex-1 grid-cols-1 gap-5 p-5 md:grid-cols-2 md:gap-6 md:p-6">
        <section
          aria-label="Sedang diproses"
          className="flex min-h-0 flex-col rounded-3xl border border-amber-500/30 bg-[#1C1917] p-6"
        >
          <div className="mb-5 flex items-center justify-between border-b border-stone-800 pb-4">
            <div className="flex items-center gap-3">
              <Clock className="h-8 w-8 text-amber-400" aria-hidden="true" />
              <h2 className="font-display text-3xl font-extrabold tracking-tight text-amber-300">
                Sedang Diproses
              </h2>
            </div>
            <span className="rounded-2xl bg-amber-500/15 px-4 py-1.5 font-display text-2xl font-extrabold text-amber-300 tabular-nums">
              {preparing.length}
            </span>
          </div>

          {preparing.length === 0 ? (
            <div className="flex flex-1 items-center justify-center text-center text-xl font-medium text-stone-500">
              Belum ada antrean diproses
            </div>
          ) : (
            <div className="grid auto-rows-max grid-cols-2 gap-4 overflow-y-auto pr-1 sm:grid-cols-3">
              {preparing.map((row) => (
                <div
                  key={row.id}
                  className="flex items-center justify-center rounded-2xl border border-amber-500/35 bg-stone-900 py-6 font-display text-5xl font-extrabold tracking-tight text-amber-300 tabular-nums lg:text-6xl"
                >
                  {row.queue_number}
                </div>
              ))}
            </div>
          )}
        </section>

        <section
          aria-label="Siap diambil"
          className="flex min-h-0 flex-col rounded-3xl border-2 border-emerald-500/60 bg-emerald-950/35 p-6"
        >
          <div className="mb-5 flex items-center justify-between border-b border-emerald-800/70 pb-4">
            <div className="flex items-center gap-3">
              <BellRing className="h-8 w-8 text-emerald-400" aria-hidden="true" />
              <h2 className="font-display text-3xl font-extrabold tracking-tight text-emerald-300">
                Siap Diambil
              </h2>
            </div>
            <span className="rounded-2xl bg-emerald-500/20 px-4 py-1.5 font-display text-2xl font-extrabold text-emerald-300 tabular-nums">
              {ready.length}
            </span>
          </div>

          {ready.length === 0 ? (
            <div className="flex flex-1 items-center justify-center text-center text-xl font-medium text-emerald-200/50">
              Menunggu pesanan siap
            </div>
          ) : (
            <div
              ref={readyGridRef}
              className="grid auto-rows-max grid-cols-2 gap-4 overflow-y-auto pr-1 sm:grid-cols-3"
            >
              {ready.map((row) => {
                const isNew = pulseIds.includes(row.id);
                return (
                  <div
                    key={row.id}
                    data-queue-id={row.id}
                    className={`flex items-center justify-center rounded-2xl border-2 py-6 font-display text-5xl font-extrabold tracking-tight tabular-nums lg:text-6xl ${
                      isNew
                        ? 'border-emerald-300 bg-emerald-500 text-stone-950'
                        : 'border-emerald-400/70 bg-emerald-600 text-white'
                    }`}
                  >
                    {row.queue_number}
                  </div>
                );
              })}
            </div>
          )}
        </section>
      </main>
    </div>
  );
}

import { useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  BarChart3,
  ChefHat,
  Coffee,
  Download,
  Monitor,
  ShoppingBag,
  ArrowRight,
  ShieldCheck,
  Terminal,
} from 'lucide-react';
import { isEmailAllowedForRoute, ROUTE_META, useAuth } from '../lib/supabase';
import { STORE_NAME } from '../lib/format';
import { useStaggerEntrance } from '../lib/motion';
import { PasswordModal } from '../components/PasswordModal';
import type { AppRoute } from '../types';

const MODE_CARDS: Array<{
  route: AppRoute;
  title: string;
  description: string;
  icon: typeof ShoppingBag;
  accent: string;
}> = [
  {
    route: '/kasir',
    title: 'Kasir',
    description: 'Input pesanan, hitung pembayaran Tunai/QRIS, dan serahkan pesanan.',
    icon: ShoppingBag,
    accent: 'bg-amber-100 text-amber-900 border-amber-200',
  },
  {
    route: '/dapur',
    title: 'Dapur / Tablet',
    description: 'Antrean masak real-time layar sentuh dengan notifikasi siap ambil.',
    icon: ChefHat,
    accent: 'bg-orange-100 text-orange-900 border-orange-200',
  },
  {
    route: '/antrian',
    title: 'Layar Antrean',
    description: 'Tampilan 16:9 kontras tinggi untuk memantau nomor antrean pelanggan.',
    icon: Monitor,
    accent: 'bg-emerald-100 text-emerald-900 border-emerald-200',
  },
  {
    route: '/rekap',
    title: 'Rekap & Menu',
    description: 'Laporan omzet harian/bulanan, riwayat transaksi, dan kelola menu.',
    icon: BarChart3,
    accent: 'bg-stone-100 text-stone-900 border-stone-200',
  },
];

export function PortalPage() {
  const { session } = useAuth();
  const navigate = useNavigate();
  const gridRef = useRef<HTMLDivElement>(null);
  const [selectedRoute, setSelectedRoute] = useState<AppRoute | null>(null);

  useStaggerEntrance(gridRef, '.portal-card', []);

  const handleOpenMode = (route: AppRoute) => {
    if (isEmailAllowedForRoute(session?.user?.email, route)) {
      navigate(route);
      return;
    }
    setSelectedRoute(route);
  };

  return (
    <div className="min-h-screen bg-[#FFFBF2] text-stone-900">
      <main className="mx-auto flex min-h-screen max-w-5xl flex-col justify-center px-4 py-10 sm:px-6 lg:px-8">
        <header className="mb-10 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
          <div>
            <div className="mb-3 inline-flex items-center gap-2 rounded-full border border-amber-300 bg-amber-100/80 px-3.5 py-1 text-xs font-bold tracking-wide text-amber-900 uppercase">
              <Coffee className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Sistem Operasional Toko</span>
            </div>
            <h1 className="font-display text-3xl font-extrabold tracking-tight text-stone-900 sm:text-4xl">
              {STORE_NAME}
            </h1>
            <p className="mt-1.5 text-base text-stone-600">
              Pilih mode perangkat yang ingin dioperasikan.
            </p>
          </div>

          {session?.user?.email && (
            <div className="inline-flex items-center gap-2 self-start rounded-xl border border-emerald-200 bg-emerald-50 px-3.5 py-2 text-xs font-semibold text-emerald-900 sm:self-auto">
              <ShieldCheck className="h-4 w-4 text-emerald-700" aria-hidden="true" />
              <span>Sesi aktif: {session.user.email}</span>
            </div>
          )}
        </header>

        <div
          ref={gridRef}
          className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:gap-6"
        >
          {MODE_CARDS.map((card) => {
            const Icon = card.icon;
            const roleMeta = ROUTE_META[card.route];
            const alreadyAllowed = isEmailAllowedForRoute(
              session?.user?.email,
              card.route
            );

            return (
              <button
                key={card.route}
                type="button"
                onClick={() => handleOpenMode(card.route)}
                className="portal-card group flex flex-col justify-between rounded-2xl border border-[#E7DCC8] bg-white p-6 text-left shadow-xs transition duration-200 hover:-translate-y-0.5 hover:border-amber-700/50 hover:shadow-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800 focus-visible:ring-offset-2"
              >
                <div>
                  <div className="flex items-start justify-between gap-3">
                    <div
                      className={`flex h-12 w-12 items-center justify-center rounded-xl border ${card.accent}`}
                    >
                      <Icon className="h-6 w-6" aria-hidden="true" />
                    </div>
                    <span className="rounded-lg bg-stone-100 px-2.5 py-1 text-xs font-semibold text-stone-700">
                      {alreadyAllowed ? 'Sesi Siap' : roleMeta.roleHint}
                    </span>
                  </div>

                  <h2 className="mt-5 font-display text-xl font-bold text-stone-900">
                    {card.title}
                  </h2>
                  <p className="mt-1.5 text-sm leading-relaxed text-stone-600">
                    {card.description}
                  </p>
                </div>

                <div className="mt-6 flex items-center gap-1.5 text-sm font-bold text-amber-800">
                  <span>{alreadyAllowed ? 'Buka Halaman' : 'Buka dengan Password'}</span>
                  <ArrowRight
                    className="h-4 w-4 transition-transform duration-200 group-hover:translate-x-1"
                    aria-hidden="true"
                  />
                </div>
              </button>
            );
          })}
        </div>

        <section
          aria-label="Unduh aplikasi desktop Java 17"
          className="mt-6 flex flex-col gap-4 rounded-2xl border border-[#E7DCC8] bg-white p-5 shadow-xs sm:flex-row sm:items-center sm:justify-between"
        >
          <div className="flex items-start gap-3.5">
            <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl border border-amber-200 bg-amber-100 text-amber-900">
              <Terminal className="h-5 w-5" aria-hidden="true" />
            </div>
            <div>
              <h2 className="font-display text-base font-bold text-stone-900">
                Aplikasi Desktop Java 17 (Swing + JDBC + Java 2D)
              </h2>
              <p className="mt-0.5 text-sm text-stone-600">
                Versi desktop PBO yang berbagi basis data PostgreSQL Supabase dengan Web POS ini
                (mendukung fallback otomatis ke SQLite lokal saat offline).
              </p>
            </div>
          </div>

          <a
            href="/downloads/java-pos.zip"
            download="java-pos.zip"
            className="inline-flex shrink-0 items-center justify-center gap-2 rounded-xl bg-amber-800 px-4 py-2.5 text-sm font-bold text-white transition hover:bg-amber-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-800 focus-visible:ring-offset-2"
          >
            <Download className="h-4 w-4" aria-hidden="true" />
            <span>Unduh Paket Java POS (.zip)</span>
          </a>
        </section>
      </main>

      <PasswordModal
        route={selectedRoute}
        onSuccess={(route) => {
          setSelectedRoute(null);
          navigate(route);
        }}
        onCancel={() => setSelectedRoute(null)}
      />
    </div>
  );
}

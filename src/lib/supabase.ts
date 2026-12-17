import { createClient, type Session } from '@supabase/supabase-js';
import {
  createContext,
  createElement,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from 'react';
import type { AppRoute } from '../types';

const supabaseUrl = import.meta.env.VITE_SUPABASE_URL as string;
const supabaseAnonKey = import.meta.env.VITE_SUPABASE_ANON_KEY as string;

if (!supabaseUrl || !supabaseAnonKey) {
  throw new Error('VITE_SUPABASE_URL dan VITE_SUPABASE_ANON_KEY wajib diatur di .env');
}

export const supabase = createClient(supabaseUrl, supabaseAnonKey);

export const OWNER_EMAIL = 'owner@toko.internal';
export const KASIR_EMAIL = 'kasir@toko.internal';
export const DISPLAY_EMAIL = 'display@toko.internal';

export const ALLOWED_EMAILS_BY_ROUTE: Record<AppRoute, readonly string[]> = {
  '/rekap': [OWNER_EMAIL],
  '/kasir': [KASIR_EMAIL, OWNER_EMAIL],
  '/dapur': [DISPLAY_EMAIL, OWNER_EMAIL],
  '/antrian': [DISPLAY_EMAIL, OWNER_EMAIL],
};

export const ROUTE_META: Record<
  AppRoute,
  { title: string; subtitle: string; roleHint: string }
> = {
  '/kasir': {
    title: 'Mode Kasir',
    subtitle: 'Masukkan password Kasir atau Owner',
    roleHint: 'Kasir / Owner',
  },
  '/dapur': {
    title: 'Tablet Dapur',
    subtitle: 'Masukkan password Display atau Owner',
    roleHint: 'Display / Owner',
  },
  '/antrian': {
    title: 'Layar Antrean',
    subtitle: 'Masukkan password Display atau Owner',
    roleHint: 'Display / Owner',
  },
  '/rekap': {
    title: 'Rekap & Kelola Menu',
    subtitle: 'Khusus Owner — masukkan password Owner',
    roleHint: 'Khusus Owner',
  },
};

export function isEmailAllowedForRoute(
  email: string | undefined | null,
  route: AppRoute
): boolean {
  if (!email) return false;
  return ALLOWED_EMAILS_BY_ROUTE[route].includes(email.toLowerCase());
}

export async function signInForRoute(route: AppRoute, password: string): Promise<void> {
  const cleanPassword = password.trim();
  if (!cleanPassword) {
    throw new Error('Password tidak boleh kosong.');
  }

  const candidates = ALLOWED_EMAILS_BY_ROUTE[route];
  let lastError: Error | null = null;

  for (const email of candidates) {
    const { data, error } = await supabase.auth.signInWithPassword({
      email,
      password: cleanPassword,
    });
    if (!error && data.session) {
      return;
    }
    lastError = error ? new Error(error.message) : null;
  }

  if (lastError && /network|fetch/i.test(lastError.message)) {
    throw new Error('Gagal terhubung ke server. Periksa koneksi internet Anda.');
  }
  throw new Error('Password salah atau tidak memiliki akses ke mode ini.');
}

interface AuthContextValue {
  session: Session | null;
  loading: boolean;
  signOut: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    supabase.auth.getSession().then(({ data }) => {
      if (!active) return;
      setSession(data.session ?? null);
      setLoading(false);
    });

    const { data: listener } = supabase.auth.onAuthStateChange((_event, nextSession) => {
      setSession(nextSession ?? null);
      setLoading(false);
    });

    return () => {
      active = false;
      listener.subscription.unsubscribe();
    };
  }, []);

  const signOut = async () => {
    await supabase.auth.signOut();
  };

  return createElement(
    AuthContext.Provider,
    { value: { session, loading, signOut } },
    children
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth harus digunakan di dalam AuthProvider');
  }
  return ctx;
}

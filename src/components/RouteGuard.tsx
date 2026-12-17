import type { ReactNode } from 'react';
import { useNavigate } from 'react-router-dom';
import { Loader2 } from 'lucide-react';
import { isEmailAllowedForRoute, useAuth } from '../lib/supabase';
import { PasswordModal } from './PasswordModal';
import type { AppRoute } from '../types';

interface RouteGuardProps {
  route: AppRoute;
  children: ReactNode;
}

export function RouteGuard({ route, children }: RouteGuardProps) {
  const { session, loading } = useAuth();
  const navigate = useNavigate();

  if (loading) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-[#FFFBF2] text-stone-700">
        <div className="flex items-center gap-2.5 rounded-2xl border border-amber-200 bg-white px-5 py-3 shadow-sm">
          <Loader2 className="h-5 w-5 animate-spin text-amber-800" aria-hidden="true" />
          <span className="text-sm font-semibold">Memeriksa sesi akses...</span>
        </div>
      </div>
    );
  }

  const email = session?.user?.email;
  const authorized = isEmailAllowedForRoute(email, route);

  if (!authorized) {
    const mismatchNotice = email
      ? `Sesi aktif (${email}) tidak memiliki akses ke halaman ini. Masukkan password yang sesuai untuk beralih mode.`
      : undefined;

    return (
      <div className="min-h-screen bg-[#FFFBF2]">
        <PasswordModal
          route={route}
          notice={mismatchNotice}
          onSuccess={() => {
            // Session state updates via onAuthStateChange
          }}
          onCancel={() => navigate('/', { replace: true })}
        />
      </div>
    );
  }

  return <>{children}</>;
}

import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Lock } from 'lucide-react';
import { useAuth } from '../lib/supabase';

interface LockButtonProps {
  variant?: 'light' | 'dark' | 'subtle';
}

export function LockButton({ variant = 'light' }: LockButtonProps) {
  const { signOut } = useAuth();
  const navigate = useNavigate();
  const [busy, setBusy] = useState(false);

  const handleLock = async () => {
    if (busy) return;
    setBusy(true);
    try {
      await signOut();
      navigate('/', { replace: true });
    } finally {
      setBusy(false);
    }
  };

  const styles =
    variant === 'subtle'
      ? 'border border-stone-800/70 bg-stone-900/60 px-2.5 py-1.5 text-xs text-stone-400 hover:border-stone-700 hover:text-stone-200'
      : variant === 'dark'
        ? 'border border-stone-700 bg-stone-900 px-3.5 py-2 text-sm text-stone-200 hover:bg-stone-800'
        : 'border border-amber-300 bg-white px-3.5 py-2 text-sm text-stone-800 hover:bg-amber-50';

  return (
    <button
      type="button"
      onClick={handleLock}
      disabled={busy}
      className={`inline-flex items-center gap-1.5 rounded-xl font-semibold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-600 disabled:opacity-60 ${styles}`}
    >
      <Lock className="h-3.5 w-3.5" aria-hidden="true" />
      <span>Kunci / Ganti Mode</span>
    </button>
  );
}

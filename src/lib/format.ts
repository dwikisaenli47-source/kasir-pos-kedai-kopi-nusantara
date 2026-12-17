import type { Order, OrderStatus } from '../types';

export const STORE_NAME = 'Kedai Kopi Nusantara';

export function formatRupiah(amount: number): string {
  const safe = Number.isFinite(amount) ? Math.round(amount) : 0;
  return `Rp ${new Intl.NumberFormat('id-ID').format(safe)}`;
}

export function getWibDateString(date: Date = new Date()): string {
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Jakarta',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(date);
}

export function getWibDayRange(dateStr: string = getWibDateString()): {
  start: string;
  end: string;
} {
  return {
    start: `${dateStr}T00:00:00+07:00`,
    end: `${dateStr}T23:59:59.999+07:00`,
  };
}

export function getWibPeriodRange(
  period: 'today' | '7d' | 'month',
  now: Date = new Date()
): { start: string; end: string } {
  const todayStr = getWibDateString(now);
  const { end } = getWibDayRange(todayStr);

  if (period === 'today') {
    return getWibDayRange(todayStr);
  }

  if (period === '7d') {
    const startDate = new Date(`${todayStr}T00:00:00+07:00`);
    startDate.setUTCDate(startDate.getUTCDate() - 6);
    const startStr = getWibDateString(startDate);
    return {
      start: `${startStr}T00:00:00+07:00`,
      end,
    };
  }

  return {
    start: `${todayStr.slice(0, 7)}-01T00:00:00+07:00`,
    end,
  };
}

export function formatWibTime(iso: string): string {
  return new Intl.DateTimeFormat('id-ID', {
    timeZone: 'Asia/Jakarta',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(new Date(iso));
}

export function formatWibDateTime(iso: string): string {
  const datePart = new Intl.DateTimeFormat('id-ID', {
    timeZone: 'Asia/Jakarta',
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  }).format(new Date(iso));
  return `${datePart}, ${formatWibTime(iso)} WIB`;
}

export const ORDER_STATUS_META: Record<
  OrderStatus,
  { label: string; badgeClass: string }
> = {
  PREPARING: {
    label: 'Diproses',
    badgeClass: 'bg-amber-100 text-amber-900 border-amber-300',
  },
  READY: {
    label: 'Siap Diambil',
    badgeClass: 'bg-emerald-100 text-emerald-900 border-emerald-300',
  },
  COMPLETED: {
    label: 'Selesai',
    badgeClass: 'bg-stone-100 text-stone-700 border-stone-300',
  },
  VOID: {
    label: 'Dibatalkan',
    badgeClass: 'bg-red-100 text-red-800 border-red-300',
  },
};

export function buildReceiptText(order: Order): string {
  const lines = [
    STORE_NAME,
    `No. Antrean : ${order.queue_number}`,
    `Waktu       : ${formatWibDateTime(order.created_at)}`,
    '--------------------------------',
  ];

  for (const item of order.items) {
    lines.push(`${item.qty}x ${item.name} — ${formatRupiah(item.price * item.qty)}`);
    if (item.note?.trim()) {
      lines.push(`   Catatan: ${item.note.trim()}`);
    }
  }

  lines.push('--------------------------------');
  lines.push(`Metode Bayar: ${order.payment_method}`);
  lines.push(`Total       : ${formatRupiah(order.total_price)}`);
  if (order.payment_method === 'TUNAI' && order.cash_received !== null) {
    lines.push(`Tunai       : ${formatRupiah(order.cash_received)}`);
    lines.push(`Kembalian   : ${formatRupiah(order.change_amount ?? 0)}`);
  }
  lines.push('Terima kasih atas pesanan Anda!');
  return lines.join('\n');
}

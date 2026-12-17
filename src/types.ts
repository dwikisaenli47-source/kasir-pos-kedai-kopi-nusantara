export type PaymentMethod = 'TUNAI' | 'QRIS';
export type OrderStatus = 'PREPARING' | 'READY' | 'COMPLETED' | 'VOID';
export type AppRoute = '/kasir' | '/dapur' | '/antrian' | '/rekap';

export interface Product {
  id: string;
  name: string;
  price: number;
  category: string;
  is_available: boolean;
  created_at: string;
}

export interface OrderItem {
  product_id: string;
  name: string;
  price: number;
  qty: number;
  note?: string;
}

export interface Order {
  id: string;
  queue_number: string;
  items: OrderItem[];
  total_price: number;
  payment_method: PaymentMethod;
  cash_received: number | null;
  change_amount: number | null;
  status: OrderStatus;
  created_at: string;
}

export interface CartItem extends OrderItem {}

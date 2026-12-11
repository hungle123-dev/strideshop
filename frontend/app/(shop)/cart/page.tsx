import type { Metadata } from 'next';
import { CartView } from '@/components/cart/CartView';

export const metadata: Metadata = {
  title: 'Giỏ hàng',
  robots: { index: false, follow: false },
};

/** Trang giỏ (CART-02): giỏ là riêng của từng khách nên toàn bộ dữ liệu tải ở client. */
export default function CartPage() {
  return (
    <div className="mx-auto max-w-5xl px-4 py-8">
      <h1 className="font-display mb-6 text-3xl font-bold uppercase">Giỏ hàng</h1>
      <CartView />
    </div>
  );
}

import type { Metadata } from 'next';
import { CartContents } from '@/features/cart';
import { t } from '@/shared/i18n';

export const metadata: Metadata = {
  title: t.cart.title,
  robots: { index: false, follow: false },
};

/** Trang giỏ (CART-02): giỏ là riêng của từng khách nên toàn bộ dữ liệu tải ở client. */
export default function CartPage() {
  return (
    <div className="mx-auto max-w-5xl px-4 py-8">
      <h1 className="mb-6 font-heading text-3xl font-bold uppercase">{t.cart.title}</h1>
      <CartContents />
    </div>
  );
}

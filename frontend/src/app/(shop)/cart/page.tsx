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
    <div className="shell py-8 lg:py-12">
      <h1 className="mb-8 page-title">{t.cart.title}</h1>
      <CartContents />
    </div>
  );
}

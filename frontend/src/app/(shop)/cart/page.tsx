import { Suspense } from 'react';
import type { Metadata } from 'next';
import { CartContents } from '@/features/cart';
import { getShippingPolicy } from '@/shared/lib/shipping-policy.server';
import { t } from '@/shared/i18n';

export const metadata: Metadata = {
  title: t.cart.title,
  robots: { index: false, follow: false },
};

/**
 * Trang giỏ (CART-02): giỏ là riêng của từng khách nên tải ở client. Điều kiện giao hàng là của cả
 * shop, đọc ở server (REV-07, U-12) rồi truyền xuống.
 */
export default function CartPage() {
  return (
    <div className="shell py-8 lg:py-12">
      <h1 className="mb-8 page-title">{t.cart.title}</h1>
      <Suspense fallback={<CartContents shipping={null} />}>
        <CartWithShipping />
      </Suspense>
    </div>
  );
}

async function CartWithShipping() {
  const shipping = await getShippingPolicy().catch(() => null);
  return <CartContents shipping={shipping} />;
}

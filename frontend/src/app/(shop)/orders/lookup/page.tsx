import type { Metadata } from 'next';
import { Suspense } from 'react';
import { OrderLookup } from '@/features/ordering';
import { t } from '@/shared/i18n';

export const metadata: Metadata = {
  title: t.orders.lookup.title,
  robots: { index: false, follow: false },
};

/**
 * Tra cứu đơn (ORD-13): cho khách vãng lai, link từ email đơn hàng và chân trang. Form đọc
 * `?number=` nên nằm trong `<Suspense>` theo Cache Components.
 */
export default function OrderLookupPage() {
  return (
    <Suspense fallback={null}>
      <OrderLookup />
    </Suspense>
  );
}

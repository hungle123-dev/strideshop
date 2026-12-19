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
    <div className="mx-auto max-w-3xl px-4 py-8 sm:px-6 lg:py-12">
      <h1 className="mb-6 page-title">{t.orders.lookup.title}</h1>
      <Suspense fallback={null}>
        <OrderLookup />
      </Suspense>
    </div>
  );
}

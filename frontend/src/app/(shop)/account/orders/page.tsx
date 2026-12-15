import type { Metadata } from 'next';
import { Suspense } from 'react';
import { OrderHistory } from '@/features/ordering';
import { t } from '@/shared/i18n';

export const metadata: Metadata = { title: t.orders.title };

/** Lịch sử đơn (WEB-13): đọc `?page=` bằng `useSearchParams` nên phải nằm trong `<Suspense>`. */
export default function OrdersPage() {
  return (
    <>
      <h1 className="mb-6 font-heading text-3xl font-bold uppercase">{t.orders.title}</h1>
      <Suspense fallback={null}>
        <OrderHistory />
      </Suspense>
    </>
  );
}

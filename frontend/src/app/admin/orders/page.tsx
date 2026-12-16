import type { Metadata } from 'next';
import { Suspense } from 'react';
import { StaffOrderList } from '@/features/ordering';
import { t } from '@/shared/i18n';

export const metadata: Metadata = { title: t.staff.orders.title };

/** Danh sách đơn cho staff (WEB-16): bộ lọc đọc từ URL bằng `useSearchParams` nên cần `<Suspense>`. */
export default function StaffOrdersPage() {
  return (
    <>
      <h1 className="mb-6 font-heading text-3xl font-bold uppercase">{t.staff.orders.title}</h1>
      <Suspense fallback={null}>
        <StaffOrderList />
      </Suspense>
    </>
  );
}

import type { Metadata } from 'next';
import { Suspense } from 'react';
import { StaffOrderList } from '@/features/ordering';
import { t } from '@/shared/i18n';

export const metadata: Metadata = { title: t.staff.orders.title };

/** Danh sách đơn cho staff (WEB-16): bộ lọc đọc từ URL bằng `useSearchParams` nên cần `<Suspense>`. */
export default function StaffOrdersPage() {
  return (
    <>
      <h1 className="page-title">{t.staff.orders.title}</h1>
      <p className="mt-1 mb-5 text-sm text-muted-foreground">{t.staff.orders.intro}</p>
      <Suspense fallback={null}>
        <StaffOrderList />
      </Suspense>
    </>
  );
}

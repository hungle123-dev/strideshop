import type { Metadata } from 'next';
import { Suspense } from 'react';
import { AdminProductList } from '@/features/catalog/admin';
import { t } from '@/shared/i18n';

export const metadata: Metadata = { title: t.staff.products.title };

/** Danh sách sản phẩm (WEB-15): bộ lọc đọc từ URL bằng `useSearchParams` nên cần `<Suspense>`. */
export default function AdminProductsPage() {
  return (
    <Suspense fallback={null}>
      <AdminProductList />
    </Suspense>
  );
}

'use client';

import Link from 'next/link';
import { useSession } from '@/features/identity';
import { StatLink } from '@/shared/components/stat-link';
import { t } from '@/shared/i18n';
import { routes, withQuery } from '@/shared/lib/routes';
import { isAdmin } from '@/shared/lib/session';
import { Button } from '@/shared/ui/button';
import { useAdminProducts } from '../../hooks/use-admin-products';
import { PRODUCT_STATUSES } from '../../lib/admin-product-filter';
import type { ProductStatus } from '../../lib/types';

/** Số sản phẩm theo trạng thái ở trang tổng quan. Nhân viên không có quyền catalog thì không vẽ gì. */
export function CatalogOverview() {
  const session = useSession();
  if (session.status !== 'signed-in' || !isAdmin(session.account)) return null;
  return (
    <section aria-labelledby="catalog" className="space-y-4">
      <div className="flex items-center justify-between gap-4">
        <h2 id="catalog" className="text-lg font-semibold">
          {t.staff.overview.catalog}
        </h2>
        <Button asChild>
          <Link href={routes.adminNewProduct}>{t.staff.products.create}</Link>
        </Button>
      </div>
      <div className="grid grid-cols-3 gap-3 sm:gap-4">
        {PRODUCT_STATUSES.map((status) => (
          <ProductCount key={status} status={status} />
        ))}
      </div>
    </section>
  );
}

function ProductCount({ status }: { status: ProductStatus }) {
  const query = `status=${status}`;
  const products = useAdminProducts(query);
  return (
    <StatLink
      href={withQuery(routes.adminProducts, query)}
      label={t.staff.products.statuses[status]}
      value={products.data?.totalElements ?? null}
    />
  );
}

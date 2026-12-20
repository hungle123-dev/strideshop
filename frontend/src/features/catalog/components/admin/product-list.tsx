'use client';

import { ChevronRight } from 'lucide-react';
import Image from 'next/image';
import Link from 'next/link';
import { useRouter, useSearchParams } from 'next/navigation';
import { FilterTabs } from '@/shared/components/filter-tabs';
import { Pagination } from '@/shared/components/pagination';
import { t } from '@/shared/i18n';
import { formatDateTime } from '@/shared/lib/date';
import { routes, withQuery } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { Input } from '@/shared/ui/input';
import { Label } from '@/shared/ui/label';
import { useAdminProducts } from '../../hooks/use-admin-products';
import {
  adminProductQuery,
  MAX_QUERY,
  parseAdminProductFilter,
  PRODUCT_STATUSES,
  type AdminProductFilter,
} from '../../lib/admin-product-filter';
import type { AdminProductSummary } from '../../lib/types';
import { LoadError } from './form-fields';
import { ProductStatusBadge } from './product-status-badge';

const p = t.staff.products;

const hrefFor = (filter: AdminProductFilter) =>
  withQuery(routes.adminProducts, adminProductQuery(filter));

/** Mọi sản phẩm kể cả bản nháp, vừa sửa đứng trước; tìm theo tên hoặc mã, lọc trạng thái (WEB-15). */
export function AdminProductList() {
  const filter = parseAdminProductFilter(useSearchParams());
  const query = adminProductQuery(filter);
  const products = useAdminProducts(query);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="page-title">{p.title}</h1>
          <p className="mt-1 text-sm text-muted-foreground">{p.intro}</p>
        </div>
        <Button asChild>
          <Link href={routes.adminNewProduct}>{p.create}</Link>
        </Button>
      </div>
      <FilterTabs
        label={p.statusTabs}
        tabs={(['', ...PRODUCT_STATUSES] as const).map((status) => ({
          label: status ? p.statuses[status] : p.allStatuses,
          href: hrefFor({ ...filter, status, page: 1 }),
          active: status === filter.status,
        }))}
      />
      {/* key: URL đổi (Back, xóa lọc) thì các ô lấy lại giá trị theo URL */}
      <Filters key={query} filter={filter} />
      {products.isPending && <p className="text-muted-foreground">{p.loading}</p>}
      {products.isError && <LoadError onRetry={() => void products.refetch()} />}
      {products.isSuccess && products.data.content.length === 0 && (
        <div className="space-y-4 py-12 text-center">
          <p>{products.data.totalElements > 0 ? p.emptyPage : p.empty}</p>
          {products.data.totalElements > 0 && (
            <Button asChild variant="outline">
              <Link href={hrefFor({ ...filter, page: 1 })}>{p.backToFirstPage}</Link>
            </Button>
          )}
        </div>
      )}
      {products.isSuccess && products.data.content.length > 0 && (
        <>
          <p className="text-sm text-muted-foreground">{p.found(products.data.totalElements)}</p>
          <ProductTable products={products.data.content} />
          <Pagination
            current={filter.page}
            total={products.data.totalPages}
            hrefFor={(page) => hrefFor({ ...filter, page })}
          />
        </>
      )}
    </div>
  );
}

function Filters({ filter }: { filter: AdminProductFilter }) {
  const router = useRouter();

  const apply = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    // form không có `page`: lọc lại thì về trang 1
    router.push(
      hrefFor(parseAdminProductFilter({ get: (name) => form.get(name) as string | null })),
    );
  };

  return (
    <form role="search" onSubmit={apply} className="flex flex-wrap items-end gap-3">
      <div className="w-full max-w-xs space-y-1.5">
        <Label htmlFor="admin-product-q">{p.search}</Label>
        <Input
          id="admin-product-q"
          name="q"
          type="search"
          maxLength={MAX_QUERY}
          defaultValue={filter.q}
        />
      </div>
      {/* tìm lại thì vẫn ở tab đang xem */}
      <input type="hidden" name="status" value={filter.status} />
      <Button type="submit" variant="outline" className="admin:h-10">
        {p.apply}
      </Button>
      {filter.q && (
        <Button asChild variant="ghost">
          <Link href={hrefFor({ ...filter, q: '', page: 1 })}>{p.clear}</Link>
        </Button>
      )}
    </form>
  );
}

const HEADINGS = [p.product, p.status, p.gender, p.line, p.colorwayCount, p.updatedAt];

function ProductTable({ products }: { products: AdminProductSummary[] }) {
  return (
    <div className="panel-table">
      <table className="catalog-table w-full text-left text-sm">
        <thead className="border-b bg-muted text-xs text-muted-foreground">
          <tr>
            {HEADINGS.map((heading) => (
              <th key={heading} scope="col" className="px-4 py-3 font-medium">
                {heading}
              </th>
            ))}
            <td />
          </tr>
        </thead>
        <tbody>
          {products.map((product) => (
            <tr key={product.id} className="relative border-t hover:bg-muted/50">
              <td className="px-4 py-2">
                <div className="flex items-center gap-3">
                  <div className="relative size-10 shrink-0 overflow-hidden rounded-lg bg-muted sm:size-14">
                    {product.imageUrl && (
                      <Image
                        src={product.imageUrl}
                        alt=""
                        fill
                        sizes="56px"
                        className="object-cover"
                      />
                    )}
                  </div>
                  <Link
                    href={routes.adminProduct(product.id)}
                    // phủ cả dòng: bấm đâu trên dòng cũng mở sản phẩm
                    className="font-semibold after:absolute after:inset-0 hover:underline"
                  >
                    {product.name}
                  </Link>
                </div>
              </td>
              <td className="px-4 py-2">
                <ProductStatusBadge status={product.status} />
              </td>
              <td className="px-4 py-2">{p.genders[product.gender]}</td>
              <td className="px-4 py-2">{p.lines[product.line]}</td>
              <td className="px-4 py-2 tabular-nums">{product.colorwayCount}</td>
              <td className="px-4 py-2 whitespace-nowrap">{formatDateTime(product.updatedAt)}</td>
              <td className="px-4 py-2">
                <ChevronRight aria-hidden className="size-4 text-muted-foreground" />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

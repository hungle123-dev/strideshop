'use client';

import Image from 'next/image';
import Link from 'next/link';
import { useRouter, useSearchParams } from 'next/navigation';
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
import { CONTROL, LoadError } from './form-fields';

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
        <h1 className="font-heading text-3xl font-bold uppercase">{p.title}</h1>
        <Button asChild>
          <Link href={routes.adminNewProduct}>{p.create}</Link>
        </Button>
      </div>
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
      <div className="space-y-1.5">
        <Label htmlFor="admin-product-status">{p.status}</Label>
        <select
          id="admin-product-status"
          name="status"
          defaultValue={filter.status}
          className={`${CONTROL} h-9`}
        >
          <option value="">{p.allStatuses}</option>
          {PRODUCT_STATUSES.map((status) => (
            <option key={status} value={status}>
              {p.statuses[status]}
            </option>
          ))}
        </select>
      </div>
      <Button type="submit">{p.apply}</Button>
      {(filter.q || filter.status) && (
        <Button asChild variant="ghost">
          <Link href={routes.adminProducts}>{p.clear}</Link>
        </Button>
      )}
    </form>
  );
}

const HEADINGS = [p.image, p.name, p.line, p.gender, p.status, p.colorwayCount, p.updatedAt];

function ProductTable({ products }: { products: AdminProductSummary[] }) {
  return (
    <div className="overflow-x-auto rounded-lg border">
      <table className="w-full min-w-3xl text-left text-sm">
        <thead className="bg-muted">
          <tr>
            {HEADINGS.map((heading) => (
              <th key={heading} scope="col" className="px-4 py-2 font-medium">
                {heading}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {products.map((product) => (
            <tr key={product.id} className="border-t hover:bg-muted/50">
              <td className="px-4 py-2">
                <div className="relative size-12 bg-muted">
                  {product.imageUrl && (
                    <Image
                      src={product.imageUrl}
                      alt=""
                      fill
                      sizes="48px"
                      className="object-cover"
                    />
                  )}
                </div>
              </td>
              <td className="px-4 py-2">
                <Link
                  href={routes.adminProduct(product.id)}
                  className="font-semibold underline underline-offset-4"
                >
                  {product.name}
                </Link>
              </td>
              <td className="px-4 py-2">{p.lines[product.line]}</td>
              <td className="px-4 py-2">{p.genders[product.gender]}</td>
              <td className="px-4 py-2">{p.statuses[product.status]}</td>
              <td className="px-4 py-2">{product.colorwayCount}</td>
              <td className="px-4 py-2 whitespace-nowrap">{formatDateTime(product.updatedAt)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

import { t } from '@/shared/i18n';
import { parsePage } from '@/shared/lib/pagination';
import type { ProductStatus } from './types';

/** Lọc danh sách sản phẩm của admin (WEB-15); nằm trên URL như danh sách đơn. */
export interface AdminProductFilter {
  q: string;
  status: ProductStatus | '';
  page: number;
}

export const PRODUCT_STATUSES = Object.keys(t.staff.products.statuses) as ProductStatus[];

/** Như `@Size(max = 100)` ở backend. */
export const MAX_QUERY = 100;

/** URL sửa tay được: giá trị lạ thì coi như không lọc, thay vì để API trả 400. */
export function parseAdminProductFilter(params: {
  get(name: string): string | null;
}): AdminProductFilter {
  const status = params.get('status') as ProductStatus;
  return {
    q: (params.get('q') ?? '').trim().slice(0, MAX_QUERY),
    status: PRODUCT_STATUSES.includes(status) ? status : '',
    page: parsePage(params.get('page')),
  };
}

export function adminProductQuery({ q, status, page }: AdminProductFilter): string {
  const query = new URLSearchParams();
  if (q) query.set('q', q);
  if (status) query.set('status', status);
  if (page > 1) query.set('page', String(page));
  return query.toString();
}

import { routes, withQuery } from '@/shared/lib/routes';
import { PAGE_SIZE } from '../lib/search-config';
import { type Filters, serializeFilters, updateFilters } from './filters';

/** URL PLP của một danh mục với bộ lọc (dạng chuẩn). */
export const listingHref = (category: string, filters: Filters) =>
  withQuery(routes.category(category), serializeFilters(filters));

/** URL của trang `page`, giữ nguyên bộ lọc. */
export const pageHref = (category: string, filters: Filters, page: number) =>
  listingHref(category, updateFilters(filters, { page }));

/** Tham số gửi `GET /products`: dạng chuẩn + danh mục + trang + cỡ trang. */
export function toApiQuery(category: string, filters: Filters, pageSize = PAGE_SIZE): string {
  const params = serializeFilters(filters);
  params.set('category', category);
  params.set('page', String(filters.page));
  params.set('pageSize', String(pageSize));
  return params.toString();
}

/** Canonical: bỏ bộ lọc và sắp xếp, chỉ giữ trang (docs/07 §6). */
export const canonicalHref = (category: string, page: number) =>
  withQuery(routes.category(category), page > 1 ? `page=${page}` : '');

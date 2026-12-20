import { routes, withQuery } from '@/shared/lib/routes';
import { PAGE_SIZE } from '../lib/search-config';
import { type Filters, serializeFilters, updateFilters } from './filters';

/** Phạm vi danh sách không thay đổi khi xóa bộ lọc. */
export type ListingScope = { category: string } | { q: string };

export const listingHref = (scope: ListingScope, filters: Filters) =>
  'category' in scope
    ? withQuery(routes.category(scope.category), serializeFilters(filters))
    : routes.search(scope.q, serializeFilters(filters));

/** URL của trang `page`, giữ nguyên bộ lọc. */
export const pageHref = (scope: ListingScope, filters: Filters, page: number) =>
  listingHref(scope, updateFilters(filters, { page }));

function listingParams(scope: ListingScope, filters: Filters) {
  const params = serializeFilters(filters);
  if ('category' in scope) params.set('category', scope.category);
  else if (scope.q) params.set('q', scope.q);
  return params;
}

/** Số đếm không phụ thuộc thứ tự hay trang đang xem. */
export function facetQuery(scope: ListingScope, filters: Filters): string {
  const params = listingParams(scope, filters);
  params.delete('sort');
  params.delete('page');
  return params.toString();
}

/** Danh sách và số đếm luôn dùng cùng điều kiện lọc. */
export function toApiQuery(scope: ListingScope, filters: Filters, pageSize = PAGE_SIZE): string {
  const params = listingParams(scope, filters);
  params.set('page', String(filters.page));
  params.set('pageSize', String(pageSize));
  return params.toString();
}

/** Canonical: bỏ bộ lọc và sắp xếp, chỉ giữ trang (docs/07 §6). */
export const canonicalHref = (category: string, page: number) =>
  withQuery(routes.category(category), page > 1 ? `page=${page}` : '');

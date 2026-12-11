import { apiFetch, type PageResponse } from '@/shared/lib/api-client';

/** Chỉ cần `totalElements`: `query` nên xin trang 1 cỡ 1 để response nhỏ nhất. */
export async function countProducts(query: string): Promise<number> {
  return (await apiFetch<PageResponse<unknown>>(`/products?${query}`)).totalElements;
}

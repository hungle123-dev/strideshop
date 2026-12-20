import { apiData, apiFetch, type PageResponse } from '@/shared/lib/api-client';
import type { ProductSuggestion } from '../lib/types';

/** Chỉ cần `totalElements`: `query` nên xin trang 1 cỡ 1 để response nhỏ nhất. */
export async function countProducts(query: string): Promise<number> {
  return (await apiFetch<PageResponse<unknown>>(`/products?${query}`)).totalElements;
}

/** Gợi ý khi gõ (SRCH-03). `signal` để hủy request của lần gõ trước. */
export function suggestProducts(q: string, signal?: AbortSignal): Promise<ProductSuggestion[]> {
  return apiData<ProductSuggestion[]>(`/search/suggestions?${new URLSearchParams({ q })}`, {
    signal,
  });
}

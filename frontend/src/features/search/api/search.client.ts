import { apiData, apiFetch, type PageResponse } from '@/shared/lib/api-client';
import type { ProductCardData, ProductSuggestion } from '../lib/types';

/** Chỉ tải thẻ ở trang yêu thích. Thứ tự theo danh sách đã lưu, không theo SQL. */
export async function cardsByCode(codes: string[], signal: AbortSignal) {
  const cards: ProductCardData[] = [];
  for (let i = 0; i < codes.length; i += 100) {
    const params = new URLSearchParams({ code: codes.slice(i, i + 100).join(',') });
    cards.push(
      ...(await apiData<ProductCardData[]>(`/products/cards?${params}`, {
        cache: 'no-store',
        signal,
      })),
    );
  }
  return cards;
}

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

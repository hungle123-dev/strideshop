import { apiData } from '@/shared/lib/api-client';
import type { FacetCounts } from '../lib/types';

/** Dùng chung cho danh sách trên server và bản nháp trong sheet trên điện thoại. */
export function getFacets(query: string, signal?: AbortSignal) {
  return apiData<FacetCounts>(`/products/facets?${query}`, { signal });
}

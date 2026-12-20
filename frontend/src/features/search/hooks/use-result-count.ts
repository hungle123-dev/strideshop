'use client';

import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { countProducts } from '../api/search.client';
import type { Filters } from '../lib/filters';
import { getFacets } from '../api/facets';
import { facetQuery, type ListingScope, toApiQuery } from '../lib/listing-urls';

/** Số kết quả của một bộ lọc nháp (sheet mobile); chỉ gọi khi `enabled`. */
export function useResultCount(scope: ListingScope, draft: Filters, enabled: boolean) {
  const query = toApiQuery(scope, { ...draft, page: 1 }, 1);
  return useQuery({
    queryKey: ['product-listing', 'count', query],
    queryFn: () => countProducts(query),
    enabled,
    placeholderData: keepPreviousData, // giữ số cũ trong lúc đếm lại, nút không nhảy chữ
    staleTime: 60_000,
  });
}

export function useDraftFacets(scope: ListingScope, draft: Filters, enabled: boolean) {
  const query = facetQuery(scope, draft);
  return useQuery({
    queryKey: ['product-listing', 'facets', query],
    queryFn: ({ signal }) => getFacets(query, signal),
    enabled,
    retry: false,
  });
}

'use client';

import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { countProducts } from '../api/search.client';
import type { Filters } from '../lib/filters';
import { toApiQuery } from '../lib/listing-urls';

/** Số kết quả của một bộ lọc nháp (sheet mobile); chỉ gọi khi `enabled`. */
export function useResultCount(category: string, draft: Filters, enabled: boolean) {
  const query = toApiQuery(category, { ...draft, page: 1 }, 1);
  return useQuery({
    queryKey: ['product-listing', 'count', query],
    queryFn: () => countProducts(query),
    enabled,
    placeholderData: keepPreviousData, // giữ số cũ trong lúc đếm lại, nút không nhảy chữ
    staleTime: 60_000,
  });
}

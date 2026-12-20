'use client';

import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { suggestProducts } from '../api/search.client';

/** FR-SRCH-07: gợi ý từ 2 ký tự. */
export const MIN_QUERY_LENGTH = 2;

/** Chờ khách ngừng gõ chừng này mới hỏi server. */
export const DEBOUNCE_MS = 250;

/**
 * Gợi ý cho chữ đang gõ.
 *
 * - Chờ ngừng gõ {@link DEBOUNCE_MS}: gõ "giay" không bắn bốn request.
 * - Mỗi chữ một `queryKey`. Chữ đổi thì request cũ mất người xem, React Query hủy nó qua `signal`;
 *   lỡ nó vẫn về muộn thì cũng chỉ vào cache của chữ cũ, không đè kết quả của chữ mới.
 * - `keepPreviousData`: trong lúc chờ, danh sách cũ còn đó, ô gợi ý không nháy trống.
 */
export function useSuggestions(typed: string) {
  const q = useDebouncedValue(typed.trim(), DEBOUNCE_MS);
  const enabled = q.length >= MIN_QUERY_LENGTH && typed.trim().length >= MIN_QUERY_LENGTH;
  const query = useQuery({
    queryKey: ['search-suggestions', q],
    queryFn: ({ signal }) => suggestProducts(q, signal),
    enabled,
    placeholderData: keepPreviousData,
    staleTime: 60_000,
  });
  return {
    q,
    enabled,
    suggestions: enabled ? (query.data ?? []) : [],
    // đã có câu trả lời cho đúng chữ đang chờ: dùng để nói "không có gợi ý"
    settled: enabled && query.isSuccess && !query.isPlaceholderData,
  };
}

function useDebouncedValue<T>(value: T, delayMs: number): T {
  const [debounced, setDebounced] = useState(value);
  useEffect(() => {
    const timer = setTimeout(() => setDebounced(value), delayMs);
    return () => clearTimeout(timer);
  }, [value, delayMs]);
  return debounced;
}

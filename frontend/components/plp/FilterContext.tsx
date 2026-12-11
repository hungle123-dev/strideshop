'use client';

import { usePathname, useRouter } from 'next/navigation';
import { createContext, use, useOptimistic, useTransition } from 'react';
import { type Filters, filtersQuery } from '@/lib/filters';

interface FilterState {
  /** Bộ lọc đang hiển thị: đổi ngay khi bấm, trước khi server trả trang mới. */
  filters: Filters;
  /** Đổi URL sang bộ lọc mới; server đọc URL và render lại danh sách. */
  apply: (next: Filters) => void;
  isPending: boolean;
}

const FilterContext = createContext<FilterState | null>(null);

/**
 * Cầu nối URL ↔ giao diện lọc (WEB-04). `filters` do server parse từ URL truyền xuống, nên URL vẫn
 * là nguồn sự thật: back/forward đổi URL → server render lại → `filters` mới chảy xuống đây.
 *
 * `useOptimistic` cho checkbox đổi ngay lúc bấm; khi transition điều hướng xong, giá trị lạc quan
 * tự bị thay bằng `filters` thật từ server.
 */
export function FilterProvider({
  filters,
  children,
}: {
  filters: Filters;
  children: React.ReactNode;
}) {
  const router = useRouter();
  const pathname = usePathname();
  const [isPending, startTransition] = useTransition();
  const [optimistic, setOptimistic] = useOptimistic(filters);

  const apply = (next: Filters) => {
    startTransition(() => {
      setOptimistic(next);
      // push (không replace): mỗi lần lọc là một mục lịch sử, nút Back quay về bộ lọc trước
      router.push(`${pathname}${filtersQuery(next)}`, { scroll: false });
    });
  };

  return (
    <FilterContext value={{ filters: optimistic, apply, isPending }}>{children}</FilterContext>
  );
}

export function useFilters(): FilterState {
  const state = use(FilterContext);
  if (!state) throw new Error('useFilters must be used inside <FilterProvider>');
  return state;
}

/** Làm mờ danh sách trong lúc chờ kết quả của bộ lọc mới. */
export function PendingResults({ children }: { children: React.ReactNode }) {
  const { isPending } = useFilters();
  return (
    <div aria-busy={isPending} className={isPending ? 'opacity-50 transition-opacity' : undefined}>
      {children}
    </div>
  );
}

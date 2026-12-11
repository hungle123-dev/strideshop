'use client';

import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { SlidersHorizontal } from 'lucide-react';
import { useState } from 'react';
import { Button } from '@/components/ui/button';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
  SheetTrigger,
} from '@/components/ui/sheet';
import { apiFetch, type PageResponse } from '@/lib/api/client';
import { clearFilters, countActive, type Filters, toApiQuery } from '@/lib/filters';
import { useFilters } from './FilterContext';
import { type FilterOptions, FilterPanel } from './FilterPanel';

/** Chỉ cần `totalElements`: xin trang 1 cỡ 1 để response nhỏ nhất. */
function useResultCount(category: string, draft: Filters, enabled: boolean) {
  const query = toApiQuery(category, { ...draft, page: 1 }, 1);
  return useQuery({
    queryKey: ['plp-count', query],
    queryFn: async () =>
      (await apiFetch<PageResponse<unknown>>(`/products?${query}`)).totalElements,
    enabled,
    placeholderData: keepPreviousData, // giữ số cũ trong lúc đếm lại, nút không nhảy chữ
    staleTime: 60_000,
  });
}

/**
 * Bộ lọc trên mobile (WEB-04 co giãn, docs/07 §4): sheet có bản nháp riêng, bấm chọn không đổi URL
 * ngay mà chỉ đếm lại số kết quả; "Xem N sản phẩm" mới áp dụng (một mục lịch sử) và đóng sheet.
 * Đóng sheet bằng X/Esc thì bỏ bản nháp.
 */
export function MobileFilters({ category, options }: { category: string; options: FilterOptions }) {
  const { filters, apply } = useFilters();
  const [open, setOpen] = useState(false);
  const [draft, setDraft] = useState(filters);
  const { data: count, isFetching } = useResultCount(category, draft, open);
  const active = countActive(filters);

  const onOpenChange = (next: boolean) => {
    if (next) setDraft(filters); // mở lại luôn bắt đầu từ bộ lọc đang áp dụng
    setOpen(next);
  };

  return (
    <Sheet open={open} onOpenChange={onOpenChange}>
      <SheetTrigger asChild>
        <Button variant="outline" className="lg:hidden">
          <SlidersHorizontal />
          Lọc{active > 0 && ` (${active})`}
        </Button>
      </SheetTrigger>
      <SheetContent side="right" className="w-full gap-0 sm:max-w-sm">
        <SheetHeader className="border-b">
          <SheetTitle>Bộ lọc</SheetTitle>
          <SheetDescription className="sr-only">
            Chọn bộ lọc rồi bấm Xem sản phẩm để áp dụng.
          </SheetDescription>
        </SheetHeader>
        <div className="flex-1 overflow-y-auto px-4 py-2">
          <FilterPanel options={options} value={draft} onChange={setDraft} />
        </div>
        <SheetFooter className="grid grid-cols-[auto_1fr] gap-2 border-t">
          <Button variant="outline" onClick={() => setDraft(clearFilters(draft))}>
            Xóa tất cả
          </Button>
          <Button
            aria-busy={isFetching}
            onClick={() => {
              apply(draft);
              setOpen(false);
            }}
          >
            {count === undefined ? 'Xem sản phẩm' : `Xem ${count} sản phẩm`}
          </Button>
        </SheetFooter>
      </SheetContent>
    </Sheet>
  );
}

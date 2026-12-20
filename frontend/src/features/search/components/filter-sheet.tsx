'use client';

import { SlidersHorizontal } from 'lucide-react';
import { useState } from 'react';
import { t } from '@/shared/i18n';
import { Button } from '@/shared/ui/button';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
  SheetTrigger,
} from '@/shared/ui/sheet';
import { useFilters } from './filter-context';
import { useDraftFacets, useResultCount } from '../hooks/use-result-count';
import type { FilterOptions } from '../lib/filter-options';
import { clearFilters, countActive } from '../lib/filters';
import { FilterPanel } from './filter-panel';

/**
 * Bộ lọc trên mobile (WEB-04 co giãn, docs/07 §4): sheet có bản nháp riêng, bấm chọn không đổi URL
 * ngay mà chỉ đếm lại số kết quả; "Xem N sản phẩm" mới áp dụng (một mục lịch sử) và đóng sheet.
 * Đóng sheet bằng X/Esc thì bỏ bản nháp.
 */
export function FilterSheet({ options }: { options: FilterOptions }) {
  const { scope, filters, apply } = useFilters();
  const [open, setOpen] = useState(false);
  const [draft, setDraft] = useState(filters);
  const { data: count, isFetching } = useResultCount(scope, draft, open);
  const { data: facets } = useDraftFacets(scope, draft, open);

  const onOpenChange = (next: boolean) => {
    if (next) setDraft(filters); // mở lại luôn bắt đầu từ bộ lọc đang áp dụng
    setOpen(next);
  };

  return (
    <Sheet open={open} onOpenChange={onOpenChange}>
      <SheetTrigger asChild>
        <Button variant="outline" className="lg:hidden">
          <SlidersHorizontal />
          {t.listing.openFilters(countActive(filters))}
        </Button>
      </SheetTrigger>
      <SheetContent side="right" className="w-full gap-0 sm:max-w-sm">
        <SheetHeader className="border-b">
          <SheetTitle>{t.listing.filters}</SheetTitle>
          <SheetDescription className="sr-only">{t.listing.sheetHint}</SheetDescription>
        </SheetHeader>
        <div className="flex-1 overflow-y-auto px-4 py-2">
          <FilterPanel options={options} facets={facets} value={draft} onChange={setDraft} />
        </div>
        <SheetFooter className="grid grid-cols-[auto_1fr] gap-2 border-t">
          <Button variant="outline" onClick={() => setDraft(clearFilters(draft))}>
            {t.listing.clearAll}
          </Button>
          <Button
            aria-busy={isFetching}
            onClick={() => {
              apply(draft);
              setOpen(false);
            }}
          >
            {t.listing.showResults(count)}
          </Button>
        </SheetFooter>
      </SheetContent>
    </Sheet>
  );
}

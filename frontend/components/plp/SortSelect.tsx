'use client';

import { SORTS, type Sort, updateFilters } from '@/lib/filters';
import { useFilters } from './FilterContext';
import { SORT_LABEL } from './filter-labels';

/** Sắp xếp: `<select>` gốc của trình duyệt, dùng được bằng bàn phím và trình đọc màn hình. */
export function SortSelect() {
  const { filters, apply } = useFilters();
  return (
    <label className="flex shrink-0 items-center gap-2 text-sm">
      <span className="text-muted-foreground">Sắp xếp</span>
      <select
        value={filters.sort}
        onChange={(e) => apply(updateFilters(filters, { sort: e.target.value as Sort }))}
        className="h-9 rounded-md border bg-background px-2"
      >
        {SORTS.map((sort) => (
          <option key={sort} value={sort}>
            {SORT_LABEL[sort]}
          </option>
        ))}
      </select>
    </label>
  );
}

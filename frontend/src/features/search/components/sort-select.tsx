'use client';

import { t } from '@/shared/i18n';
import { Select } from '@/shared/ui/select';
import { SORTS } from '../lib/search-config';
import { useFilters } from './filter-context';
import { sortLabel } from '../lib/filter-labels';
import { type Sort, updateFilters } from '../lib/filters';

/** Sắp xếp: `<select>` gốc của trình duyệt, dùng được bằng bàn phím và trình đọc màn hình. */
export function SortSelect() {
  const { filters, apply } = useFilters();
  return (
    <label className="flex shrink-0 items-center gap-2 text-sm">
      <span className="sr-only text-muted-foreground min-[420px]:not-sr-only">
        {t.listing.sort}
      </span>
      <Select
        value={filters.sort}
        onChange={(e) => apply(updateFilters(filters, { sort: e.target.value as Sort }))}
        className="w-36 min-[420px]:w-44"
      >
        {SORTS.map((sort) => (
          <option key={sort} value={sort}>
            {sortLabel(sort)}
          </option>
        ))}
      </Select>
    </label>
  );
}

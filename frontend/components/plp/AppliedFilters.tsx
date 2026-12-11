'use client';

import { X } from 'lucide-react';
import { clearFilters, countActive, MULTI_KEYS, toggleFilter, updateFilters } from '@/lib/filters';
import { useFilters } from './FilterContext';
import { priceLabel, valueLabel } from './filter-labels';

/** "Bộ lọc đang chọn": mỗi giá trị một nút bỏ, cộng "Xóa tất cả" (OBS-07). */
export function AppliedFilters() {
  const { filters, apply } = useFilters();
  if (countActive(filters) === 0) return null;

  const chips: { key: string; label: string; remove: () => void }[] = [];
  for (const key of MULTI_KEYS) {
    for (const value of filters[key]) {
      chips.push({
        key: `${key}-${value}`,
        label: key === 'size' ? `Size ${value}` : valueLabel(key, value),
        remove: () => apply(toggleFilter(filters, key, value)),
      });
    }
  }
  if (filters.priceMin !== undefined || filters.priceMax !== undefined) {
    chips.push({
      key: 'price',
      label: priceLabel(filters.priceMin, filters.priceMax),
      remove: () => apply(updateFilters(filters, { priceMin: undefined, priceMax: undefined })),
    });
  }
  if (filters.onSale) {
    chips.push({
      key: 'onSale',
      label: 'Đang giảm giá',
      remove: () => apply(updateFilters(filters, { onSale: false })),
    });
  }

  return (
    <div className="flex flex-wrap items-center gap-2" aria-label="Bộ lọc đang chọn" role="group">
      {chips.map((chip) => (
        <button
          key={chip.key}
          type="button"
          onClick={chip.remove}
          aria-label={`Bỏ lọc ${chip.label}`}
          className="inline-flex items-center gap-1 rounded-full border px-3 py-1 text-sm hover:bg-muted"
        >
          {chip.label}
          <X className="size-3.5" />
        </button>
      ))}
      <button
        type="button"
        onClick={() => apply(clearFilters(filters))}
        className="text-sm underline underline-offset-4"
      >
        Xóa tất cả
      </button>
    </div>
  );
}

'use client';

import { X } from 'lucide-react';
import { t } from '@/shared/i18n';
import { useFilters } from './filter-context';
import { priceLabel, valueLabel } from '../lib/filter-labels';
import { clearFilters, countActive, MULTI_KEYS, toggleFilter, updateFilters } from '../lib/filters';

/** "Bộ lọc đang chọn": mỗi giá trị một nút bỏ, cộng "Xóa tất cả" (OBS-07). */
export function AppliedFilters() {
  const { filters, apply } = useFilters();
  if (countActive(filters) === 0) return null;

  const chips: { key: string; label: string; remove: () => void }[] = [];
  for (const key of MULTI_KEYS) {
    for (const value of filters[key]) {
      chips.push({
        key: `${key}-${value}`,
        label: key === 'size' ? t.listing.sizeChip(value) : valueLabel(key, value),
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
      label: t.listing.onSale,
      remove: () => apply(updateFilters(filters, { onSale: false })),
    });
  }

  return (
    <div className="flex flex-wrap items-center gap-2" aria-label={t.listing.applied} role="group">
      {chips.map((chip) => (
        <button
          key={chip.key}
          type="button"
          onClick={chip.remove}
          aria-label={t.listing.removeFilter(chip.label)}
          className="inline-flex items-center gap-1.5 rounded-full bg-muted px-4 py-2 text-sm font-medium hover:bg-border"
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
        {t.listing.clearAll}
      </button>
    </div>
  );
}

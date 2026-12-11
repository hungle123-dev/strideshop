'use client';

import { useId } from 'react';
import { cn } from '@/lib/utils';
import { type Filters, type MultiKey, toggleFilter, updateFilters } from '@/lib/filters';
import { useFilters } from './FilterContext';
import { COLOR_SWATCH, FILTER_TITLE, PRICE_RANGES, valueLabel } from './filter-labels';

export interface FilterOptions {
  gender: readonly string[];
  line: readonly string[];
  sport: readonly string[];
  color: readonly string[];
  size: readonly string[];
}

/**
 * Các nhóm lọc (docs/07 §4, OBS-05..07). Mặc định đọc/ghi thẳng URL qua `useFilters` (sidebar
 * desktop: bấm là áp dụng ngay). Sheet trên mobile truyền `value`/`onChange` để sửa một bản nháp,
 * chỉ áp dụng khi bấm "Xem N sản phẩm".
 */
export function FilterPanel({
  options,
  value,
  onChange,
}: {
  options: FilterOptions;
  value?: Filters;
  onChange?: (next: Filters) => void;
}) {
  const context = useFilters();
  const filters = value ?? context.filters;
  const apply = onChange ?? context.apply;
  const priceName = useId(); // hai panel (sidebar + sheet) không được chung nhóm radio
  const priceKey = `${filters.priceMin ?? ''}-${filters.priceMax ?? ''}`;

  return (
    <div className="divide-y">
      <label className="flex cursor-pointer items-center gap-2 pb-4 font-medium">
        <input
          type="checkbox"
          className="size-4 accent-foreground"
          checked={filters.onSale}
          onChange={() => apply(updateFilters(filters, { onSale: !filters.onSale }))}
        />
        Đang giảm giá
      </label>

      {(['gender', 'line', 'sport', 'color', 'size'] as MultiKey[]).map((key) =>
        options[key].length === 0 ? null : (
          <details key={key} open className="group py-3">
            <summary className="cursor-pointer list-none font-medium">
              {FILTER_TITLE[key]}
              {filters[key].length > 0 && (
                <span className="ml-1 text-muted-foreground">({filters[key].length})</span>
              )}
            </summary>
            <fieldset
              className={cn('mt-2', key === 'size' ? 'grid grid-cols-3 gap-1' : 'space-y-1')}
            >
              <legend className="sr-only">{FILTER_TITLE[key]}</legend>
              {options[key].map((value) => {
                const checked = filters[key].includes(value);
                const toggle = () => apply(toggleFilter(filters, key, value));
                if (key === 'size') {
                  return (
                    <label
                      key={value}
                      className={cn(
                        'flex h-9 cursor-pointer items-center justify-center border text-sm has-focus-visible:ring-2 has-focus-visible:ring-ring',
                        checked && 'border-foreground bg-foreground text-background',
                      )}
                    >
                      <input
                        type="checkbox"
                        className="sr-only"
                        checked={checked}
                        onChange={toggle}
                      />
                      {value}
                    </label>
                  );
                }
                return (
                  <label key={value} className="flex cursor-pointer items-center gap-2 text-sm">
                    <input
                      type="checkbox"
                      className="size-4 accent-foreground"
                      checked={checked}
                      onChange={toggle}
                    />
                    {key === 'color' && (
                      <span
                        aria-hidden
                        className="size-4 rounded-full border"
                        style={{ background: COLOR_SWATCH[value] }}
                      />
                    )}
                    {valueLabel(key, value)}
                  </label>
                );
              })}
            </fieldset>
          </details>
        ),
      )}

      <details open className="py-3">
        <summary className="cursor-pointer list-none font-medium">Giá</summary>
        <fieldset className="mt-2 space-y-1">
          <legend className="sr-only">Giá</legend>
          {[{ label: 'Tất cả' } as (typeof PRICE_RANGES)[number], ...PRICE_RANGES].map((range) => (
            <label key={range.label} className="flex cursor-pointer items-center gap-2 text-sm">
              <input
                type="radio"
                name={priceName}
                className="size-4 accent-foreground"
                checked={priceKey === `${range.min ?? ''}-${range.max ?? ''}`}
                onChange={() =>
                  apply(updateFilters(filters, { priceMin: range.min, priceMax: range.max }))
                }
              />
              {range.label}
            </label>
          ))}
        </fieldset>
      </details>
    </div>
  );
}

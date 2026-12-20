'use client';

import { ChevronDown } from 'lucide-react';
import { useId } from 'react';
import { t } from '@/shared/i18n';
import { cn } from '@/shared/lib/utils';
import { COLOR_SWATCH, PRICE_RANGES } from '../lib/search-config';
import { useFilters } from './filter-context';
import { valueLabel, priceRangeLabel } from '../lib/filter-labels';
import type { FilterOptions } from '../lib/filter-options';
import type { FacetCounts } from '../lib/types';
import { type Filters, MULTI_KEYS, toggleFilter, updateFilters } from '../lib/filters';

const SUMMARY = 'flex cursor-pointer list-none items-center justify-between font-semibold';
const CHEVRON = 'size-4 text-muted-foreground transition-transform group-open:rotate-180';

/**
 * Các nhóm lọc (docs/07 §4, OBS-05..07). Mặc định đọc/ghi thẳng URL qua `useFilters` (sidebar
 * desktop: bấm là áp dụng ngay). Sheet trên mobile truyền `value`/`onChange` để sửa một bản nháp,
 * chỉ áp dụng khi bấm "Xem N sản phẩm".
 */
export function FilterPanel({
  options,
  facets,
  value,
  onChange,
}: {
  options: FilterOptions;
  facets?: FacetCounts;
  value?: Filters;
  onChange?: (next: Filters) => void;
}) {
  const context = useFilters();
  const filters = value ?? context.filters;
  const apply = onChange ?? context.apply;
  const priceName = useId(); // hai panel (sidebar + sheet) không được chung nhóm radio
  const priceKey = `${filters.priceMin ?? ''}-${filters.priceMax ?? ''}`;
  const allPrices = { key: 'all', min: undefined, max: undefined };

  return (
    <div className="divide-y">
      <label className="flex cursor-pointer items-center gap-2 pb-4 font-medium">
        <input
          type="checkbox"
          className="size-4 accent-foreground"
          checked={filters.onSale}
          onChange={() => apply(updateFilters(filters, { onSale: !filters.onSale }))}
        />
        {t.listing.onSale}
      </label>

      {MULTI_KEYS.map((key) =>
        options[key].length === 0 ? null : (
          <details key={key} open className="group py-4">
            <summary className={SUMMARY}>
              <span>
                {t.listing.facetTitles[key]}
                {filters[key].length > 0 && (
                  <span className="ml-1 text-muted-foreground">({filters[key].length})</span>
                )}
              </span>
              <ChevronDown aria-hidden className={CHEVRON} />
            </summary>
            <fieldset
              className={cn('mt-2', key === 'size' ? 'grid grid-cols-3 gap-2' : 'space-y-0.5')}
            >
              <legend className="sr-only">{t.listing.facetTitles[key]}</legend>
              {options[key].map((option) => {
                const checked = filters[key].includes(option);
                // Lỗi hoặc chưa có số đếm khác với API trả về nhóm rỗng. Giữ lựa chọn
                // có thể bấm vì chỉ mục có thể chậm hơn tồn kho thực tế.
                const count = facets
                  ? (facets[key].find((item) => item.value.toLowerCase() === option.toLowerCase())
                      ?.count ?? 0)
                  : undefined;
                const muted = count === 0 && !checked;
                const toggle = () => apply(toggleFilter(filters, key, option));
                if (key === 'size') {
                  return (
                    <label
                      key={option}
                      className={cn(
                        'flex min-h-12 cursor-pointer flex-col items-center justify-center rounded-lg border text-sm transition-colors hover:border-foreground has-focus-visible:ring-2 has-focus-visible:ring-ring',
                        muted && 'bg-muted text-muted-foreground',
                        checked && 'border-foreground bg-foreground text-background',
                      )}
                    >
                      <input
                        type="checkbox"
                        className="sr-only"
                        checked={checked}
                        onChange={toggle}
                      />
                      <span>{option}</span>{' '}
                      {count !== undefined && (
                        <span className="text-xs tabular-nums">({count})</span>
                      )}
                    </label>
                  );
                }
                return (
                  <label
                    key={option}
                    className={cn(
                      'flex min-h-8 cursor-pointer items-center gap-2.5 text-sm',
                      muted && 'text-muted-foreground',
                    )}
                  >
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
                        style={{ background: COLOR_SWATCH[option] }}
                      />
                    )}
                    <span>{valueLabel(key, option)}</span>{' '}
                    {count !== undefined && (
                      <span className="ml-auto text-xs text-muted-foreground tabular-nums">
                        ({count})
                      </span>
                    )}
                  </label>
                );
              })}
            </fieldset>
          </details>
        ),
      )}

      <details open className="group py-4">
        <summary className={SUMMARY}>
          {t.listing.price}
          <ChevronDown aria-hidden className={CHEVRON} />
        </summary>
        <fieldset className="mt-2 space-y-0.5">
          <legend className="sr-only">{t.listing.price}</legend>
          {[allPrices, ...PRICE_RANGES].map((range) => (
            <label
              key={range.key}
              className="flex min-h-8 cursor-pointer items-center gap-2.5 text-sm"
            >
              <input
                type="radio"
                name={priceName}
                className="size-4 accent-foreground"
                checked={priceKey === `${range.min ?? ''}-${range.max ?? ''}`}
                onChange={() =>
                  apply(updateFilters(filters, { priceMin: range.min, priceMax: range.max }))
                }
              />
              {range === allPrices ? t.listing.allPrices : priceRangeLabel(range.key)}
            </label>
          ))}
        </fieldset>
      </details>
    </div>
  );
}

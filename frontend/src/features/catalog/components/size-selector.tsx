'use client';

import { useRef } from 'react';
import { t } from '@/shared/i18n';
import { cn } from '@/shared/lib/utils';
import type { ProductSize } from '../lib/types';

/**
 * Lưới chọn size (docs/07 §4, OBS-18): size hết hàng bị gạch, `aria-disabled`, không chọn được.
 * Là một radiogroup: Tab vào nhóm, mũi tên đi giữa các size còn hàng.
 */
export function SizeSelector({
  sizes,
  value,
  onChange,
  invalid = false,
}: {
  sizes: ProductSize[];
  value: string | null;
  onChange: (skuId: string) => void;
  /** Đã bấm "Thêm vào giỏ" mà chưa chọn size. */
  invalid?: boolean;
}) {
  const refs = useRef<(HTMLButtonElement | null)[]>([]);
  const available = sizes.filter((s) => s.availability !== 'OUT');
  const fewLeft = available.length > 0 && available.length <= 2;
  // điểm dừng Tab: size đang chọn, chưa chọn thì size còn hàng đầu tiên
  const tabStop = value ?? available[0]?.skuId;

  const move = (from: number, step: 1 | -1) => {
    for (let i = from + step; i >= 0 && i < sizes.length; i += step) {
      if (sizes[i].availability !== 'OUT') {
        refs.current[i]?.focus();
        onChange(sizes[i].skuId);
        return;
      }
    }
  };

  return (
    <div>
      <p aria-hidden className="mb-2 text-sm font-semibold">
        {t.productDetail.chooseSize}
      </p>
      <div
        role="radiogroup"
        aria-label={t.productDetail.chooseSize}
        aria-invalid={invalid || undefined}
        aria-describedby={invalid ? 'size-error' : undefined}
        className="grid grid-cols-4 gap-2 sm:grid-cols-5"
      >
        {sizes.map((size, i) => {
          const out = size.availability === 'OUT';
          const selected = size.skuId === value;
          return (
            <button
              key={size.skuId}
              ref={(el) => {
                refs.current[i] = el;
              }}
              type="button"
              role="radio"
              aria-checked={selected}
              aria-disabled={out || undefined}
              aria-label={out ? t.productDetail.sizeSoldOut(size.label) : size.label}
              tabIndex={size.skuId === tabStop ? 0 : -1}
              onClick={() => !out && onChange(size.skuId)}
              onKeyDown={(e) => {
                if (e.key === 'ArrowRight' || e.key === 'ArrowDown') {
                  e.preventDefault();
                  move(i, 1);
                } else if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') {
                  e.preventDefault();
                  move(i, -1);
                }
              }}
              className={cn(
                'h-12 rounded-lg border border-input text-sm font-medium transition-colors outline-none focus-visible:ring-2 focus-visible:ring-ring',
                out && 'cursor-not-allowed bg-muted text-muted-foreground line-through',
                !out && !selected && 'hover:border-foreground',
                selected && 'border-foreground bg-foreground text-background',
                invalid && !selected && 'border-destructive',
              )}
            >
              {size.label}
            </button>
          );
        })}
      </div>
      {fewLeft && (
        <p className="mt-2 text-sm font-medium text-sale">{t.productDetail.fewSizesLeft}</p>
      )}
      {invalid && (
        <p id="size-error" role="alert" className="mt-2 text-sm text-destructive">
          {t.productDetail.sizeRequired}
        </p>
      )}
    </div>
  );
}

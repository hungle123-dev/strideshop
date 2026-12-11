import { t } from '@/shared/i18n';
import { formatMoney } from '@/shared/lib/money';
import { PRICE_CURRENCY, PRICE_RANGES } from '../lib/search-config';
import type { MultiKey, Sort } from './filters';

/** Nhãn của một giá trị lọc; giá trị không có nhãn (size) hiện nguyên. */
export const valueLabel = (key: MultiKey, value: string) =>
  t.listing.facetValues[key]?.[value] ?? value;

export const sortLabel = (sort: Sort) => t.listing.sorts[sort];

export const priceRangeLabel = (key: string) => t.listing.priceRanges[key] ?? key;

/** Nhãn khoảng giá: khoảng chọn sẵn dùng tên của nó, khoảng tự nhập (URL sửa tay) thì ghi số. */
export function priceLabel(min?: number, max?: number): string {
  const preset = PRICE_RANGES.find((r) => r.min === min && r.max === max);
  if (preset) return priceRangeLabel(preset.key);
  const fmt = (amount: number) => formatMoney({ amount, currency: PRICE_CURRENCY });
  if (min !== undefined && max !== undefined) return t.listing.priceBetween(fmt(min), fmt(max));
  return min !== undefined ? t.listing.priceFrom(fmt(min)) : t.listing.priceUpTo(fmt(max ?? 0));
}

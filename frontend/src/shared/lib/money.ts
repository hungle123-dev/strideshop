import type { Money } from '@/shared/lib/api-types';

/**
 * Chỗ duy nhất format tiền (WEB-03, docs/07 §4 PriceTag). API trả số nguyên đơn vị nhỏ nhất
 * (BD-05); VND không có phần lẻ nên `amount` chính là số đồng.
 */
const formatters = new Map<string, Intl.NumberFormat>();

function formatter(currency: string): Intl.NumberFormat {
  let f = formatters.get(currency);
  if (!f) {
    f = new Intl.NumberFormat('vi-VN', { style: 'currency', currency });
    formatters.set(currency, f);
  }
  return f;
}

/** Số chữ số lẻ của tiền tệ: VND 0, USD 2. */
function fractionDigits(currency: string): number {
  return formatter(currency).resolvedOptions().maximumFractionDigits ?? 0;
}

/** `{ amount: 2500000, currency: 'VND' }` → `2.500.000 ₫`. */
export function formatMoney(money: Money): string {
  const minorPerMajor = 10 ** fractionDigits(money.currency);
  return formatter(money.currency).format(money.amount / minorPerMajor);
}

import { describe, expect, it } from 'vitest';
import { formatMoney } from '../money';

// Intl dùng khoảng trắng không ngắt (U+00A0) trước ký hiệu tiền.
const nbsp = (s: string) => s.replace(/ /g, ' ');

describe('formatMoney', () => {
  it('VND: dấu chấm phân nghìn, không phần lẻ', () => {
    expect(nbsp(formatMoney({ amount: 2_500_000, currency: 'VND' }))).toBe('2.500.000 ₫');
    expect(nbsp(formatMoney({ amount: 0, currency: 'VND' }))).toBe('0 ₫');
  });

  it('tiền có phần lẻ đổi từ đơn vị nhỏ nhất', () => {
    expect(nbsp(formatMoney({ amount: 1999, currency: 'USD' }))).toBe('19,99 US$');
  });
});

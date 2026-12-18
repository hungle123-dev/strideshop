import { describe, expect, it } from 'vitest';
import {
  checkoutSchema,
  emptyCheckout,
  toPlaceOrderRequest,
  type CheckoutValues,
} from '../lib/checkout-schema';
import { normalizePhone } from '@/shared/lib/address-fields';
import { parseStep } from '../lib/checkout-steps';

const valid: CheckoutValues = {
  ...emptyCheckout,
  email: ' guest@example.com ',
  fullName: 'Nguyen Van A',
  phone: '+84 90 123 4567',
  line1: '1 Duong ABC',
  ward: 'Phuong Ben Nghe',
  province: 'Ha Noi',
};

function errorsOf(values: Partial<CheckoutValues>) {
  const result = checkoutSchema.safeParse({ ...valid, ...values });
  return result.success
    ? {}
    : Object.fromEntries(result.error.issues.map((i) => [i.path.join('.'), i.message]));
}

describe('checkoutSchema (cùng luật với backend)', () => {
  it('nhận form hợp lệ, trim khoảng trắng', () => {
    const parsed = checkoutSchema.parse(valid);
    expect(parsed.email).toBe('guest@example.com');
  });

  it('báo thiếu field bắt buộc bằng tiếng Việt', () => {
    expect(errorsOf({ fullName: '  ', line1: '', province: '' })).toEqual({
      fullName: 'Vui lòng nhập họ và tên.',
      line1: 'Vui lòng nhập địa chỉ.',
      province: 'Vui lòng nhập tỉnh/thành phố.',
    });
  });

  it.each(['not-an-email', 'a@b', 'a b@c.vn'])('email sai: %s', (email) => {
    expect(errorsOf({ email }).email).toBe('Email chưa đúng, ví dụ ten@example.com.');
  });

  it.each(['12345', '0912', '091234567890', '1901234567'])('số điện thoại sai: %s', (phone) => {
    expect(errorsOf({ phone }).phone).toMatch(/^Số điện thoại Việt Nam/);
  });

  it.each([
    ['0901234567', '0901234567'],
    ['090 123 4567', '0901234567'],
    ['(090) 123-4567', '0901234567'],
    ['+84901234567', '0901234567'],
    ['84901234567', '0901234567'],
    ['02838123456', '02838123456'],
  ])('chuẩn hóa số điện thoại %s → %s', (raw, expected) => {
    expect(normalizePhone(raw)).toBe(expected);
    expect(errorsOf({ phone: raw }).phone).toBeUndefined();
  });

  it('giới hạn 100 ký tự như backend', () => {
    expect(errorsOf({ line2: 'x'.repeat(101) }).line2).toBe('Tối đa 100 ký tự.');
    expect(errorsOf({ line2: 'x'.repeat(100) }).line2).toBeUndefined();
  });

  it('dựng body đặt hàng: không gửi giá từng dòng, chỉ tổng và giỏ đã thấy; số điện thoại đã chuẩn hóa', () => {
    const quote = { total: { amount: 930000, currency: 'VND' }, cartVersion: 7 };
    expect(toPlaceOrderRequest(checkoutSchema.parse(valid), quote)).toEqual({
      email: 'guest@example.com',
      shippingAddress: {
        fullName: 'Nguyen Van A',
        phone: '0901234567',
        line1: '1 Duong ABC',
        line2: '',
        ward: 'Phuong Ben Nghe',
        district: '',
        province: 'Ha Noi',
      },
      shippingMethod: 'STANDARD',
      paymentMethod: 'COD',
      expectedTotal: { amount: 930000, currency: 'VND' },
      expectedCartVersion: 7,
    });
  });

  it('phường/xã bắt buộc: địa chỉ còn hai cấp từ 01/07/2025 (REV-07, U-11)', () => {
    expect(errorsOf({ ward: ' ' }).ward).toBe('Vui lòng nhập phường/xã.');
  });
});

describe('parseStep', () => {
  it.each([
    [null, 1],
    ['2', 2],
    ['3', 1],
    ['abc', 1],
  ])('?step=%s → bước %i', (raw, step) => {
    expect(parseStep(raw)).toBe(step);
  });
});

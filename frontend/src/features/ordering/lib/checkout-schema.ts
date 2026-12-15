import { z } from 'zod';
import { t } from '@/shared/i18n';
import { emailField } from '@/shared/lib/email-field';
import type { PlaceOrderRequest } from './types';

/**
 * Luật form checkout, cùng luật với backend (`PlaceOrderRequest`, `ShippingAddress`, `Email`) để
 * khách thấy lỗi ngay, không phải chờ 400. Backend vẫn kiểm lại: client chỉ là lớp tiện lợi.
 */
const MAX = 100;
const v = t.validation;

const names = t.checkout.validation.required;

const required = (name: string, max = MAX) =>
  z.string().trim().min(1, v.required(name)).max(max, v.tooLong(max));
const optional = () => z.string().trim().max(MAX, v.tooLong(MAX));

/** Như `ShippingAddress.normalizePhone`: bỏ dấu cách . - ( ), đổi +84/84 thành 0. */
export function normalizePhone(raw: string): string {
  let digits = raw.replace(/[\s.\-()]/g, '');
  if (digits.startsWith('+84')) digits = '0' + digits.slice(3);
  else if (digits.startsWith('84') && digits.length >= 11) digits = '0' + digits.slice(2);
  return digits;
}

export const checkoutSchema = z.object({
  email: emailField,
  fullName: required(names.fullName),
  phone: required(names.phone, 30).refine(
    (raw) => /^0\d{9,10}$/.test(normalizePhone(raw)),
    t.checkout.validation.phone,
  ),
  line1: required(names.line1),
  line2: optional(),
  ward: optional(),
  district: optional(),
  province: required(names.province),
  shippingMethod: z.enum(['STANDARD']),
  paymentMethod: z.enum(['COD', 'CARD']),
});

export type CheckoutValues = z.input<typeof checkoutSchema>;

export const emptyCheckout: CheckoutValues = {
  email: '',
  fullName: '',
  phone: '',
  line1: '',
  line2: '',
  ward: '',
  district: '',
  province: '',
  shippingMethod: 'STANDARD',
  paymentMethod: 'COD',
};

/**
 * Giá trị form (đã qua Zod: đã trim) → body `POST /checkout/orders`. `expectedTotal` là tổng đang
 * hiện ở tóm tắt đơn (BD-12): server tự tính lại, khác con số này thì trả 409 `PRICE_CHANGED` chứ
 * không tính khách một số tiền họ chưa thấy.
 */
export function toPlaceOrderRequest(
  values: z.output<typeof checkoutSchema>,
  expectedTotal: PlaceOrderRequest['expectedTotal'],
): PlaceOrderRequest {
  return {
    email: values.email,
    shippingAddress: {
      fullName: values.fullName,
      phone: normalizePhone(values.phone),
      line1: values.line1,
      line2: values.line2,
      ward: values.ward,
      district: values.district,
      province: values.province,
    },
    shippingMethod: values.shippingMethod,
    paymentMethod: values.paymentMethod,
    expectedTotal: { amount: expectedTotal.amount, currency: expectedTotal.currency },
  };
}

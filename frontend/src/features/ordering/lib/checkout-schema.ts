import { z } from 'zod';
import { addressFields, emptyAddress, normalizePhone } from '@/shared/lib/address-fields';
import { emailField } from '@/shared/lib/email-field';
import type { PlaceOrderRequest } from './types';

/**
 * Luật form checkout, cùng luật với backend (`PlaceOrderRequest`, `ShippingAddress`, `Email`) để
 * khách thấy lỗi ngay, không phải chờ 400. Các ô địa chỉ dùng chung với sổ địa chỉ
 * (`shared/lib/address-fields`). Backend vẫn kiểm lại: client chỉ là lớp tiện lợi.
 */
export const checkoutSchema = z.object({
  email: emailField,
  ...addressFields,
  shippingMethod: z.enum(['STANDARD']),
  paymentMethod: z.enum(['COD', 'CARD']),
});

export type CheckoutValues = z.input<typeof checkoutSchema>;

export const emptyCheckout: CheckoutValues = {
  email: '',
  ...emptyAddress,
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

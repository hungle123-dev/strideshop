import { z } from 'zod';
import { addressFields, emptyAddress, normalizePhone } from '@/shared/lib/address-fields';
import { emailField } from '@/shared/lib/email-field';
import type { CheckoutQuote, PlaceOrderRequest } from './types';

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
 * Giá trị form (đã qua Zod: đã trim) → body `POST /checkout/orders`, kèm hai điều kiện khách đang
 * thấy ở tóm tắt đơn: tổng tiền (BD-12) và phiên bản giỏ (REV-07, U-1). Server tự tính lại; khác
 * tổng thì 409 `PRICE_CHANGED`, khác giỏ (tab khác vừa đổi size, xóa món…) thì 409 `CART_CHANGED`,
 * chứ không đặt một đơn khách chưa thấy.
 */
export function toPlaceOrderRequest(
  values: z.output<typeof checkoutSchema>,
  quote: Pick<CheckoutQuote, 'total' | 'cartVersion'>,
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
    expectedTotal: { amount: quote.total.amount, currency: quote.total.currency },
    expectedCartVersion: quote.cartVersion,
  };
}

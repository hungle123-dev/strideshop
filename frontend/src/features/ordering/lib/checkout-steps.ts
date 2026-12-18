import type { CheckoutValues } from './checkout-schema';

/**
 * Các bước của `/checkout` (M3 plan D-11): một route, bước hiện tại ở `?step=` để back/forward của
 * trình duyệt đi đúng bước. Trả bằng thẻ thì nhập thẻ ở trang riêng `/checkout/payment/[orderNumber]`
 * (WEB-11): khi đó đơn đã nằm trên server, không còn là state của form.
 *
 * Hai bước (REV-07, U-10): giao hàng tiêu chuẩn là cách giao duy nhất, nên không đứng thành một bước
 * khách phải bấm qua mà không chọn gì; phí giao hàng hiện ở tóm tắt đơn.
 */
export const CHECKOUT_STEPS = [1, 2] as const;
export type CheckoutStep = (typeof CHECKOUT_STEPS)[number];
export const LAST_STEP: CheckoutStep = 2;

/** Field phải hợp lệ trước khi rời mỗi bước. */
export const STEP_FIELDS: Record<CheckoutStep, (keyof CheckoutValues)[]> = {
  1: ['email', 'fullName', 'phone', 'line1', 'line2', 'ward', 'province', 'shippingMethod'],
  2: ['paymentMethod'],
};

/** `?step=` lạ hoặc thiếu → bước 1. */
export function parseStep(raw: string | null): CheckoutStep {
  const n = Number(raw);
  return (CHECKOUT_STEPS as readonly number[]).includes(n) ? (n as CheckoutStep) : 1;
}

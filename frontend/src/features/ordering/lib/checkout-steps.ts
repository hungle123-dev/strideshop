import type { CheckoutValues } from './checkout-schema';

/**
 * Các bước của `/checkout` (M3 plan D-11): một route, bước hiện tại ở `?step=` để back/forward của
 * trình duyệt đi đúng bước. Bước 4 (nhập thẻ) là trang riêng `/checkout/payment/[orderNumber]`
 * (WEB-11): khi đó đơn đã nằm trên server, không còn là state của form.
 */
export const CHECKOUT_STEPS = [1, 2, 3] as const;
export type CheckoutStep = (typeof CHECKOUT_STEPS)[number];
export const LAST_STEP: CheckoutStep = 3;

/** Field phải hợp lệ trước khi rời mỗi bước. */
export const STEP_FIELDS: Record<CheckoutStep, (keyof CheckoutValues)[]> = {
  1: ['email', 'fullName', 'phone', 'line1', 'line2', 'ward', 'district', 'province'],
  2: ['shippingMethod'],
  3: ['paymentMethod'],
};

/** `?step=` lạ hoặc thiếu → bước 1. */
export function parseStep(raw: string | null): CheckoutStep {
  const n = Number(raw);
  return (CHECKOUT_STEPS as readonly number[]).includes(n) ? (n as CheckoutStep) : 1;
}

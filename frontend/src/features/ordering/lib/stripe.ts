import { loadStripe, type Stripe } from '@stripe/stripe-js';

/**
 * Publishable key của Stripe (test mode, `pk_test_…`), công khai nên đọc ở trình duyệt được.
 * Next.js thay `process.env.NEXT_PUBLIC_…` bằng giá trị lúc build: đổi key phải build lại.
 * Không có key → thẻ báo "chưa cấu hình", COD vẫn chạy (WEB-11).
 */
export function stripePublishableKey(): string | null {
  return process.env.NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY?.trim() || null;
}

let stripe: Promise<Stripe | null> | undefined;

/** Tải Stripe.js một lần cho cả app (theo khuyến nghị của Stripe: không gọi lại mỗi lần render). */
export function getStripe(): Promise<Stripe | null> {
  const key = stripePublishableKey();
  if (!key) return Promise.resolve(null);
  stripe ??= loadStripe(key);
  return stripe;
}

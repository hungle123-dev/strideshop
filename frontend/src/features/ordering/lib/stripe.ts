import { loadStripe, type Stripe } from '@stripe/stripe-js';

let stripe: Promise<Stripe | null> | undefined;

/**
 * Tải Stripe.js một lần cho cả app (theo khuyến nghị của Stripe: không gọi lại mỗi lần render).
 * `key` do trang đọc ở server lúc chạy (`stripePublishableKey` ở `server.ts`, M5 plan D-2); mỗi
 * lần chạy app chỉ có một key nên giữ lần tải đầu là đủ.
 */
export function getStripe(key: string | null): Promise<Stripe | null> {
  if (!key) return Promise.resolve(null);
  stripe ??= loadStripe(key);
  return stripe;
}

/**
 * Publishable key của Stripe (test mode, `pk_test_…`), đọc **lúc chạy** từ `STRIPE_PUBLISHABLE_KEY`
 * (M5 plan D-2): cùng một image chạy được mọi môi trường, đổi key không phải build lại. Không dùng
 * `NEXT_PUBLIC_…` vì Next.js thay biến đó bằng giá trị lúc build.
 *
 * Chỉ gọi ở server, sau `await connection()`: đọc trong lúc prerender thì giá trị lúc build lại bị
 * ghi vào trang. Key công khai nên trang truyền xuống component client như một prop.
 * Không có key → thẻ báo "chưa cấu hình", COD vẫn chạy (WEB-11).
 */
export function stripePublishableKey(): string | null {
  return process.env.STRIPE_PUBLISHABLE_KEY?.trim() || null;
}

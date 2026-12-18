import { ApiError } from '@/shared/lib/api-client';
import { t } from '@/shared/i18n';
import type { Money } from '@/shared/lib/api-types';

/**
 * Lượt đặt đã có kết quả cuối chưa: server lưu mọi response 2xx/4xx theo key (ORD-04), nên sau
 * 4xx phải dùng key mới. Còn lại vẫn là cùng một lượt: lỗi mạng (không có response), 5xx (server
 * đã nhả key), 409 `REQUEST_IN_PROGRESS` (lần trước chưa xong).
 */
export function isFinalFailure(error: unknown): boolean {
  return (
    error instanceof ApiError &&
    error.status >= 400 &&
    error.status < 500 &&
    error.code !== 'REQUEST_IN_PROGRESS'
  );
}

/** Lỗi phải sửa ở giỏ: đưa khách về `/cart`, nơi dòng thiếu hàng hay ngừng bán được đánh dấu. */
export function isCartProblem(error: unknown): boolean {
  return (
    error instanceof ApiError &&
    ['INSUFFICIENT_STOCK', 'CART_EMPTY', 'CART_ITEM_UNAVAILABLE'].includes(error.code)
  );
}

/**
 * Tóm tắt khách đang xem đã cũ (REV-07): giá đổi (`PRICE_CHANGED`, BD-12) hoặc giỏ đổi ở tab khác
 * (`CART_CHANGED`, U-1). Chưa đặt gì; ở lại, tải lại tóm tắt để khách xem rồi bấm lại.
 */
export function isSummaryOutdated(error: unknown): boolean {
  return error instanceof ApiError && ['PRICE_CHANGED', 'CART_CHANGED'].includes(error.code);
}

/** Hai con số trong 409 `PRICE_CHANGED` (BD-12, docs/06 §4.3). */
interface PriceChange {
  expectedTotal: Money;
  total: Money;
}

/** Tổng tiền đã đổi từ lúc khách xem tóm tắt; `null` nếu không phải lỗi đó. */
export function priceChangeOf(error: unknown): PriceChange | null {
  if (!(error instanceof ApiError) || error.code !== 'PRICE_CHANGED') return null;
  const { expectedTotal, total } = error.problem as Partial<PriceChange>;
  return expectedTotal && total ? { expectedTotal, total } : null;
}

export function orderingErrorMessage(error: unknown): string {
  const messages = t.checkout.errors;
  if (error instanceof ApiError && error.code in messages) return messages[error.code];
  return messages.generic;
}

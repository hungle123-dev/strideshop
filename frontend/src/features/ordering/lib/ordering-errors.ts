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

/**
 * Lỗi về giỏ: đưa khách về `/cart`. `CART_ALREADY_ORDERED`: tab khác vừa đặt đúng giỏ này (ORD-11);
 * hàng đã mua rời giỏ, nên ở `/cart` khách thấy giỏ đúng như hiện tại.
 */
export function isCartProblem(error: unknown): boolean {
  return (
    error instanceof ApiError &&
    ['INSUFFICIENT_STOCK', 'CART_EMPTY', 'CART_ITEM_UNAVAILABLE', 'CART_ALREADY_ORDERED'].includes(
      error.code,
    )
  );
}

/** Hai con số trong 409 `PRICE_CHANGED` (BD-12, docs/06 §4.3). */
export interface PriceChange {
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

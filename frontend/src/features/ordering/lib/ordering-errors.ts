import { ApiError } from '@/shared/lib/api-client';
import { t } from '@/shared/i18n';

/** Dòng thiếu hàng trong lỗi 409 `INSUFFICIENT_STOCK` (docs/06 §4.3). */
export interface Shortage {
  skuId: string;
  requested: number;
  available: number;
}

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

export function shortagesOf(error: unknown): Shortage[] {
  if (!(error instanceof ApiError) || error.code !== 'INSUFFICIENT_STOCK') return [];
  const { shortages } = error.problem as { shortages?: Shortage[] };
  return Array.isArray(shortages) ? shortages : [];
}

/** Lỗi về giỏ: đưa khách về `/cart` để sửa. */
export function isCartProblem(error: unknown): boolean {
  return (
    error instanceof ApiError &&
    ['INSUFFICIENT_STOCK', 'CART_EMPTY', 'CART_ITEM_UNAVAILABLE'].includes(error.code)
  );
}

export function orderingErrorMessage(error: unknown): string {
  const messages = t.checkout.errors;
  if (error instanceof ApiError && error.code in messages) return messages[error.code];
  return messages.generic;
}

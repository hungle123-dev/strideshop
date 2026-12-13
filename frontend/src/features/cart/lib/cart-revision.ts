import { ApiError } from '@/shared/lib/api-client';

/**
 * Không import React ở đây (như `short-lines.ts`): `index.ts` của cart được cả Server Component
 * dùng.
 *
 * "Phiên bản giỏ" phía client (REV-03): một mã ngẫu nhiên, đổi mỗi khi **khách** sửa giỏ. Checkout
 * ghép nó vào `Idempotency-Key`, vì body đặt đơn không chứa giỏ: cùng địa chỉ nhưng giỏ đã khác thì
 * phải là lượt đặt khác (docs/06 §4.3), nếu không server trả lại kết quả của giỏ cũ.
 *
 * - Lưu ở `localStorage` để mọi tab dùng chung, như cookie `cart_id`: sửa giỏ ở tab này thì tab đang
 *   mở checkout cũng phải dùng key mới.
 * - Server tự xóa giỏ sau khi đặt đơn **không** đổi mã này. Nhờ vậy mất mạng ngay lúc đặt rồi bấm
 *   lại vẫn gửi key cũ và nhận đúng đơn đã đặt.
 */
const STORAGE_KEY = 'strideshop.cart.revision';

export function cartRevision(): string {
  try {
    return localStorage.getItem(STORAGE_KEY) ?? '';
  } catch {
    return '';
  }
}

export function markCartChanged(): void {
  try {
    localStorage.setItem(STORAGE_KEY, crypto.randomUUID());
  } catch {
    // localStorage bị chặn: giữ hành vi cũ, key chỉ theo body
  }
}

/**
 * Sửa giỏ bị lỗi: 4xx là server chắc chắn chưa đổi gì. Lỗi mạng hoặc 5xx thì không biết, có thể giỏ
 * đã đổi mà chỉ mất response, nên coi như đã đổi.
 */
export function mayHaveChangedCart(error: unknown): boolean {
  return !(error instanceof ApiError && error.status >= 400 && error.status < 500);
}

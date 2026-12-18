import { toast } from 'sonner';
import { t } from '@/shared/i18n';
import type { Schemas } from '@/shared/lib/api-types';
import { request, type ApiResponse } from '@/shared/lib/http';
import { ApiError } from '@/shared/lib/api-client';
import { announceCartChanged } from './cart-sync';
import type { CartLine } from './types';

type MergedCart = Schemas['MergedCartResponse'];

const TIMEOUT_MS = 5_000;

/**
 * Đưa giỏ vãng lai (cookie `cart_id`) vào tài khoản vừa đăng nhập (CART-05, M4 plan D-6). Chạy trong
 * lúc `signIn` còn giữ khóa phiên, nên dùng `request` với token được đưa vào; `apiFetch` sẽ đi chờ
 * chính cái khóa đó.
 *
 * Không bao giờ ném lỗi: gộp hỏng thì khách vẫn đăng nhập được. Giỏ vãng lai lúc đó còn nguyên ở
 * server, lần đăng nhập sau gộp tiếp.
 */
export async function mergeGuestCart(accessToken: string): Promise<void> {
  try {
    const { cart, cappedSkuIds } = await mergeWithRetry(accessToken);
    const capped = cart.lines.filter((line) => cappedSkuIds.includes(line.skuId));
    if (capped.length > 0) tellCapped(capped, cart.maxQuantityPerLine);
  } catch {
    toast.error(t.cart.mergeFailed);
  } finally {
    // Giờ là giỏ khác: tab khác đang mở giỏ hay checkout đọc lại.
    announceCartChanged();
  }
}

/**
 * Mất mạng thì không biết server đã gộp hay chưa. Gửi lại vẫn an toàn: gộp rồi thì giỏ vãng lai không
 * còn, server không có gì để cộng thêm. Lỗi 4xx thì gửi lại cũng vậy thôi.
 */
async function mergeWithRetry(accessToken: string): Promise<MergedCart> {
  try {
    return await merge(accessToken);
  } catch (error) {
    // 4xx: server chắc chắn chưa đổi gì, gửi lại cũng ra đúng lỗi đó
    if (error instanceof ApiError && error.status >= 400 && error.status < 500) throw error;
    return merge(accessToken);
  }
}

async function merge(accessToken: string): Promise<MergedCart> {
  const response = await request<ApiResponse<MergedCart>>('/cart/merge', {
    method: 'POST',
    cache: 'no-store',
    headers: { Authorization: `Bearer ${accessToken}` },
    signal: AbortSignal.timeout(TIMEOUT_MS),
  });
  return response.data;
}

function tellCapped(lines: CartLine[], max: number): void {
  toast.info(t.cart.capped(max), {
    description: lines
      .map((line) => t.cart.cappedLine(line.productName ?? t.cart.unavailableName, line.sizeLabel))
      .join(', '),
    duration: 10_000, // có tên sản phẩm phải đọc, 4 giây mặc định là ngắn
  });
}

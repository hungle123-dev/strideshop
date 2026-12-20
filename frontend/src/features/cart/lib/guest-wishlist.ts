import { toast } from 'sonner';
import { t } from '@/shared/i18n';
import { request } from '@/shared/lib/http';
import type { Schemas } from '@/shared/lib/api-types';

export const WISHLIST_KEY = 'strideshop.wishlist';
export const BATCH_SIZE = 100;

export function guestWishlist(): string[] {
  const raw = localStorage.getItem(WISHLIST_KEY);
  if (!raw) return [];
  let parsed: unknown;
  try {
    parsed = JSON.parse(raw);
  } catch {
    return [];
  }
  if (!Array.isArray(parsed)) return [];
  return [
    ...new Set(
      parsed.filter((v): v is string => typeof v === 'string' && /^[A-Z0-9]{4,12}$/.test(v)),
    ),
  ];
}

export function storeGuestWishlist(codes: string[]) {
  if (codes.length) localStorage.setItem(WISHLIST_KEY, JSON.stringify(codes));
  else localStorage.removeItem(WISHLIST_KEY);
}

/** signIn đang giữ khóa phiên. Gọi trực tiếp bằng token vừa cấp như khi gộp giỏ.
 * Chỉ xóa mã đã gửi thành công, giữ các mục vừa thêm từ tab khác. */
export async function mergeGuestWishlist(token: string): Promise<void> {
  try {
    const codes = guestWishlist();
    const signal = AbortSignal.timeout(5000);
    for (let end = codes.length; end > 0; end -= BATCH_SIZE) {
      const colorwayCodes = codes.slice(Math.max(0, end - BATCH_SIZE), end);
      const body: Schemas['MergeWishlistRequest'] = { colorwayCodes };
      await request('/me/wishlist/merge', {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}` },
        body: JSON.stringify(body),
        signal,
      });
      storeGuestWishlist(guestWishlist().filter((code) => !colorwayCodes.includes(code)));
    }
  } catch {
    toast.error(t.wishlist.mergeFailed);
  }
}

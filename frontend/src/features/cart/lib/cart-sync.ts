/**
 * Báo cho các tab khác của cùng trình duyệt là giỏ vừa đổi (REV-07, U-3). Giỏ là một thứ duy nhất
 * nằm trên server (cookie `cart_id` hoặc tài khoản), nên tab nào cũng phải thấy cùng một giỏ: tab A
 * đổi số lượng thì tab B đang mở giỏ hay checkout tải lại ngay, không đợi tới lần bấm sau.
 *
 * Cùng kiểu với kênh phiên đăng nhập (`shared/lib/session.ts`). Không import React: `index.ts` của
 * cart được cả Server Component dùng.
 */
const CHANNEL = 'strideshop.cart';
const CHANGED = 'changed';

let channel: BroadcastChannel | null = null;

function open(): BroadcastChannel | null {
  if (typeof BroadcastChannel === 'undefined') return null;
  return (channel ??= new BroadcastChannel(CHANNEL));
}

/** Gọi sau mỗi lần giỏ có thể đã đổi trên server: sửa giỏ, đặt đơn, hủy đơn chưa trả. */
export function announceCartChanged(): void {
  open()?.postMessage(CHANGED);
}

/** Tin của tab khác (không bao giờ là tin của chính tab này). Trả hàm hủy đăng ký. */
export function watchCartChanges(onChange: () => void): () => void {
  const tabs = open();
  if (!tabs) return () => {};
  const listener = ({ data }: MessageEvent) => {
    if (data === CHANGED) onChange();
  };
  tabs.addEventListener('message', listener);
  return () => tabs.removeEventListener('message', listener);
}

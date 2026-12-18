import type { CheckoutValues } from './checkout-schema';

/**
 * Bản nháp form checkout (REV-07, Q-3, U-4): tải lại trang ở bước nào thì về đúng bước đó với các ô
 * đã gõ. Lưu ở `sessionStorage`: chỉ tab này đọc được, đóng tab là mất — rủi ro ngang với để trong
 * bộ nhớ của trang, mà khách không phải gõ lại từ đầu. Xóa khi đặt đơn xong và khi đăng xuất.
 *
 * Cùng chỗ là mã đơn vừa đặt (U-2): bấm Back về checkout thì giỏ đã trống, trang chỉ thẳng tới đơn
 * đó thay vì để khách tưởng chưa đặt.
 */
const DRAFT = 'strideshop.checkout.draft';
const PLACED = 'strideshop.checkout.placed';

export interface CheckoutDraft {
  values: CheckoutValues;
  /** Bước xa nhất đã vào được, như `unlocked` của CheckoutFlow. */
  unlocked: number;
}

export function readDraft(): CheckoutDraft | null {
  try {
    const raw = sessionStorage.getItem(DRAFT);
    return raw ? (JSON.parse(raw) as CheckoutDraft) : null;
  } catch {
    return null;
  }
}

export function saveDraft(draft: CheckoutDraft): void {
  try {
    sessionStorage.setItem(DRAFT, JSON.stringify(draft));
  } catch {
    // sessionStorage bị chặn (chế độ riêng tư): mất bản nháp khi tải lại, như trước
  }
}

export function forgetDraft(): void {
  try {
    sessionStorage.removeItem(DRAFT);
  } catch {
    // như trên
  }
}

export function rememberPlacedOrder(orderNumber: string): void {
  try {
    sessionStorage.setItem(PLACED, orderNumber);
  } catch {
    // như trên
  }
}

export function lastPlacedOrder(): string | null {
  try {
    return sessionStorage.getItem(PLACED);
  } catch {
    return null;
  }
}

/** Đăng xuất: máy có thể dùng chung, người sau không được thấy địa chỉ người trước vừa gõ. */
export function forgetCheckout(): void {
  forgetDraft();
  try {
    sessionStorage.removeItem(PLACED);
  } catch {
    // như trên
  }
}

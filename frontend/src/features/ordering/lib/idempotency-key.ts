/**
 * `Idempotency-Key` của lượt đặt hàng (FR-CHK-05, docs/06 §4.3).
 *
 * Luật của server: cùng key + cùng body → trả lại đúng response cũ, không đặt thêm đơn; cùng key +
 * body khác → 422. Nên ở đây key **gắn với body**:
 * - Gửi lại đúng body đó (bấm lại sau lỗi mạng/5xx, tải lại trang) → dùng lại key cũ.
 * - Body đổi (khách sửa địa chỉ) → key mới, không bao giờ gặp 422.
 *
 * Lưu ở `sessionStorage` (theo từng tab, còn qua lần tải lại trang). Gọi {@link forgetAttempt}
 * khi lượt đặt đã có kết quả cuối (2xx, hoặc 4xx mà server đã lưu) để lần sau là lượt mới.
 */
const STORAGE_KEY = 'strideshop.checkout.attempt';

interface Attempt {
  key: string;
  body: string;
}

function read(): Attempt | null {
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as Attempt) : null;
  } catch {
    return null;
  }
}

export function attemptKey(body: string): string {
  const current = read();
  if (current?.body === body) return current.key;
  const attempt: Attempt = { key: crypto.randomUUID(), body };
  try {
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(attempt));
  } catch {
    // sessionStorage bị chặn (chế độ riêng tư): vẫn đặt được, chỉ mất khả năng dùng lại key
  }
  return attempt.key;
}

export function forgetAttempt(): void {
  try {
    sessionStorage.removeItem(STORAGE_KEY);
  } catch {
    // như trên
  }
}

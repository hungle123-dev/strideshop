/**
 * `Idempotency-Key` của lượt đặt hàng (FR-CHK-05, docs/06 §4.3).
 *
 * Luật của server: cùng key + cùng body → trả lại đúng response cũ, không đặt thêm đơn; cùng key +
 * body khác → 422. Body không chứa giỏ (server đọc giỏ theo cookie), nên giỏ đổi mà giữ key cũ thì
 * server vẫn trả kết quả của giỏ cũ. Vì vậy ở đây key **gắn với body và phiên bản giỏ** (REV-03):
 * - Gửi lại đúng body đó (bấm lại sau lỗi mạng/5xx, tải lại trang) → dùng lại key cũ.
 * - Body đổi (khách sửa địa chỉ) → key mới, không bao giờ gặp 422.
 * - Khách sửa giỏ, kể cả ở tab khác (`cartRevision` đổi) → key mới, đặt đúng giỏ đang thấy.
 *
 * Lưu ở `sessionStorage` (theo từng tab, còn qua lần tải lại trang). Chỉ lưu **dấu vân tay** của
 * body, không lưu body: body có email, số điện thoại, địa chỉ của khách, không cần nằm lại trong
 * trình duyệt (G8.01: không để lộ dữ liệu nhạy cảm). Dấu vân tay chỉ để so "có cùng body không", không
 * phải bảo mật, nên một hàm băm đồng bộ, không mã hóa là đủ. Gọi {@link forgetAttempt} khi lượt
 * đặt đã có kết quả cuối (2xx, hoặc 4xx mà server đã lưu) để lần sau là lượt mới.
 */
const STORAGE_KEY = 'strideshop.checkout.attempt';

interface Attempt {
  key: string;
  fingerprint: string;
}

/** cyrb53: băm 53 bit, đồng bộ; trùng ngẫu nhiên giữa hai body gần như không xảy ra. */
export function fingerprint(text: string): string {
  let h1 = 0xdeadbeef;
  let h2 = 0x41c6ce57;
  for (let i = 0; i < text.length; i++) {
    const ch = text.charCodeAt(i);
    h1 = Math.imul(h1 ^ ch, 2654435761);
    h2 = Math.imul(h2 ^ ch, 1597334677);
  }
  h1 = Math.imul(h1 ^ (h1 >>> 16), 2246822507) ^ Math.imul(h2 ^ (h2 >>> 13), 3266489909);
  h2 = Math.imul(h2 ^ (h2 >>> 16), 2246822507) ^ Math.imul(h1 ^ (h1 >>> 13), 3266489909);
  return (4294967296 * (2097151 & h2) + (h1 >>> 0)).toString(36);
}

function read(): Attempt | null {
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as Attempt) : null;
  } catch {
    return null;
  }
}

export function attemptKey(body: string, cartRevision: string): string {
  const current = read();
  const print = fingerprint(`${cartRevision}\n${body}`);
  if (current?.fingerprint === print) return current.key;
  const attempt: Attempt = { key: crypto.randomUUID(), fingerprint: print };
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

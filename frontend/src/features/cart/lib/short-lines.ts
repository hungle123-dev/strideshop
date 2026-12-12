/**
 * Không import React ở đây: `index.ts` của cart được cả Server Component dùng (ADR-0009); hook
 * nằm ở `hooks/use-short-lines.ts`.
 *
 * Dòng giỏ không đủ hàng lúc đặt (409 `INSUFFICIENT_STOCK`, WEB-10): checkout ghi vào đây rồi đưa
 * khách về `/cart`, trang giỏ đánh dấu các dòng đó. Lưu ở `sessionStorage` để còn sau khi chuyển
 * trang/tải lại; khách sửa hoặc xóa dòng thì dòng đó hết bị đánh dấu.
 */
export interface ShortLine {
  skuId: string;
  available: number;
}

const STORAGE_KEY = 'strideshop.cart.shortLines';
const EMPTY: ShortLine[] = [];
const listeners = new Set<() => void>();

// useSyncExternalStore cần cùng một tham chiếu khi dữ liệu không đổi: nhớ chuỗi đã parse.
let cachedRaw: string | null = null;
let cachedLines: ShortLine[] = EMPTY;

function readRaw(): string | null {
  try {
    return sessionStorage.getItem(STORAGE_KEY);
  } catch {
    return null;
  }
}

function snapshot(): ShortLine[] {
  const raw = readRaw();
  if (raw !== cachedRaw) {
    cachedRaw = raw;
    try {
      cachedLines = raw ? (JSON.parse(raw) as ShortLine[]) : EMPTY;
    } catch {
      cachedLines = EMPTY;
    }
  }
  return cachedLines;
}

function write(lines: ShortLine[]) {
  try {
    if (lines.length === 0) sessionStorage.removeItem(STORAGE_KEY);
    else sessionStorage.setItem(STORAGE_KEY, JSON.stringify(lines));
  } catch {
    // sessionStorage bị chặn: chỉ mất phần đánh dấu, giỏ vẫn đúng
  }
  listeners.forEach((listener) => listener());
}

export function rememberShortLines(lines: ShortLine[]): void {
  write(lines);
}

export function forgetShortLine(skuId: string): void {
  write(snapshot().filter((line) => line.skuId !== skuId));
}

/** Cho `useShortLines` (hooks/use-short-lines.ts): đăng ký nghe thay đổi. */
export function subscribeShortLines(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function shortLinesSnapshot(): ShortLine[] {
  return snapshot();
}

export const NO_SHORT_LINES = EMPTY;

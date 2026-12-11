import { ApiError } from '@/shared/lib/api-client';
import { t } from '@/shared/i18n';

/** Thông báo dễ hiểu theo `code` lỗi của API (docs/06 §3); lỗi khác (mạng, 500) dùng câu chung. */
export function cartErrorMessage(error: unknown): string {
  const messages: Record<string, string> = t.cart.errors;
  if (error instanceof ApiError && error.code in messages) return messages[error.code];
  return t.cart.errors.generic;
}

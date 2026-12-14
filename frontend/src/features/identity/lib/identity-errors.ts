import { t } from '@/shared/i18n';
import { ApiError } from '@/shared/lib/api-client';

export function identityErrorMessage(error: unknown): string {
  const messages = t.account.errors;
  if (error instanceof ApiError && error.code in messages) return messages[error.code];
  return messages.generic;
}

/** Lỗi đăng ký thuộc về một ô thì hiện ngay dưới ô đó; `null` là lỗi chung của cả form. */
export function registerErrorField(error: unknown): 'email' | 'password' | null {
  if (!(error instanceof ApiError)) return null;
  if (error.code === 'EMAIL_TAKEN') return 'email';
  if (error.code === 'PASSWORD_TOO_COMMON') return 'password';
  return null;
}

/** 400 lúc đăng nhập nghĩa là mật khẩu không thể đúng (quá ngắn): với khách cũng là gõ sai. */
export function loginErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.code === 'VALIDATION_FAILED') {
    return t.account.errors.INVALID_CREDENTIALS;
  }
  return identityErrorMessage(error);
}

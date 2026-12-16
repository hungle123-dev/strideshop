import { t } from '@/shared/i18n';
import { ApiError } from '@/shared/lib/api-client';

const errors: Record<string, string> = t.staff.products.errors;

export const isConflict = (error: unknown) =>
  error instanceof ApiError && error.code === 'CONCURRENT_MODIFICATION';

/** Không biết server đã làm hay chưa: mất mạng lúc chờ trả lời, 5xx, hoặc lần trước còn đang chạy. */
export const isUncertain = (error: unknown) =>
  !(error instanceof ApiError) || error.status >= 500 || error.code === 'REQUEST_IN_PROGRESS';

export function adminErrorMessage(error: unknown): string {
  if (error instanceof ApiError && Object.hasOwn(errors, error.code)) return errors[error.code];
  return errors.generic;
}

/** Số còn bớt được trong 409 `INSUFFICIENT_STOCK` (docs/06 §4.5). */
export function availableIn(error: unknown): number | undefined {
  if (!(error instanceof ApiError) || error.code !== 'INSUFFICIENT_STOCK') return undefined;
  return (error.problem as { shortages?: { available: number }[] }).shortages?.[0]?.available;
}

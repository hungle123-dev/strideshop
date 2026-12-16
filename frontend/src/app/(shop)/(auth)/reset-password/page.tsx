import type { Metadata } from 'next';
import { ResetPasswordForm } from '@/features/identity';
import { t } from '@/shared/i18n';

export const metadata: Metadata = {
  title: t.account.resetTitle,
  robots: { index: false, follow: false },
  // Token nằm sau `#`, không bao giờ vào `Referer`; vẫn tắt hẳn cho chắc ở trang cầm token.
  referrer: 'no-referrer',
};

/** Link trong email: `/reset-password#token=…` (AUTH-03). Form tự đọc token từ `#`. */
export default function ResetPasswordPage() {
  return (
    <>
      <h1 className="mb-6 page-title">{t.account.resetTitle}</h1>
      <ResetPasswordForm />
    </>
  );
}

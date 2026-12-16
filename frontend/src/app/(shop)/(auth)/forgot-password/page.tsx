import type { Metadata } from 'next';
import { ForgotPasswordForm } from '@/features/identity';
import { t } from '@/shared/i18n';

export const metadata: Metadata = {
  title: t.account.forgotTitle,
  robots: { index: false, follow: false },
};

export default function ForgotPasswordPage() {
  return (
    <>
      <h1 className="mb-6 page-title">{t.account.forgotTitle}</h1>
      <ForgotPasswordForm />
    </>
  );
}

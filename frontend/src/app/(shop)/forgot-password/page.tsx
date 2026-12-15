import type { Metadata } from 'next';
import { ForgotPasswordForm } from '@/features/identity';
import { t } from '@/shared/i18n';

export const metadata: Metadata = {
  title: t.account.forgotTitle,
  robots: { index: false, follow: false },
};

export default function ForgotPasswordPage() {
  return (
    <div className="mx-auto max-w-sm px-4 py-12">
      <h1 className="mb-6 font-heading text-3xl font-bold uppercase">{t.account.forgotTitle}</h1>
      <ForgotPasswordForm />
    </div>
  );
}

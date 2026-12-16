import type { Metadata } from 'next';
import { Suspense } from 'react';
import { RegisterForm } from '@/features/identity';
import { t } from '@/shared/i18n';

export const metadata: Metadata = {
  title: t.account.register,
  robots: { index: false, follow: false },
};

/** Form đọc `?next=` bằng `useSearchParams` nên phải nằm trong `<Suspense>` (Cache Components). */
export default function RegisterPage() {
  return (
    <>
      <h1 className="mb-6 page-title">{t.account.register}</h1>
      <Suspense fallback={null}>
        <RegisterForm />
      </Suspense>
    </>
  );
}

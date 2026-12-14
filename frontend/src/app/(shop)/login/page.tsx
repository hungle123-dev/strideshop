import type { Metadata } from 'next';
import { Suspense } from 'react';
import { LoginForm } from '@/features/identity';
import { t } from '@/shared/i18n';

export const metadata: Metadata = {
  title: t.account.signIn,
  robots: { index: false, follow: false },
};

/** Form đọc `?next=` bằng `useSearchParams` nên phải nằm trong `<Suspense>` (Cache Components). */
export default function LoginPage() {
  return (
    <div className="mx-auto max-w-sm px-4 py-12">
      <h1 className="mb-6 font-heading text-3xl font-bold uppercase">{t.account.signIn}</h1>
      <Suspense fallback={null}>
        <LoginForm />
      </Suspense>
    </div>
  );
}

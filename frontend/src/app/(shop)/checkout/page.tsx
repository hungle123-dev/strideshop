import type { Metadata } from 'next';
import { connection } from 'next/server';
import { Suspense } from 'react';
import { CheckoutFlow } from '@/features/ordering';
import { stripePublishableKey } from '@/features/ordering/server';
import { t } from '@/shared/i18n';

export const metadata: Metadata = {
  title: t.checkout.title,
  robots: { index: false, follow: false },
};

/**
 * Checkout (WEB-10, M3 plan D-11): riêng của từng khách, toàn bộ ở client. Đọc `?step=` bằng
 * `useSearchParams` nên phải nằm trong `<Suspense>` (Cache Components).
 */
export default function CheckoutPage() {
  return (
    <div className="mx-auto max-w-5xl px-4 py-8">
      <h1 className="mb-6 font-heading text-3xl font-bold uppercase">{t.checkout.title}</h1>
      <Suspense fallback={null}>
        <Checkout />
      </Suspense>
    </div>
  );
}

/** Publishable key đọc lúc có request, không lúc build: một image cho mọi môi trường (M5 plan D-2). */
async function Checkout() {
  await connection();
  return <CheckoutFlow stripeKey={stripePublishableKey()} />;
}

import type { Metadata } from 'next';
import { connection } from 'next/server';
import { Suspense } from 'react';
import { CardPayment } from '@/features/ordering';
import { stripePublishableKey } from '@/features/ordering/server';
import { t } from '@/shared/i18n';

export const metadata: Metadata = {
  title: t.cardPayment.title,
  robots: { index: false, follow: false },
};

type Props = PageProps<'/checkout/payment/[orderNumber]'>;

/**
 * Bước 4 của checkout: nhập thẻ cho đơn vừa đặt (WEB-11). Riêng của từng khách, toàn bộ ở client;
 * đọc `params` trong `<Suspense>` theo Cache Components.
 */
export default function CardPaymentPage(props: Props) {
  return (
    <div className="mx-auto max-w-5xl px-4 py-8">
      <h1 className="mb-6 font-heading text-3xl font-bold uppercase">{t.checkout.title}</h1>
      <Suspense fallback={null}>
        <Payment {...props} />
      </Suspense>
    </div>
  );
}

async function Payment({ params }: Props) {
  const { orderNumber } = await params;
  // publishable key đọc lúc có request, không lúc build (M5 plan D-2)
  await connection();
  return <CardPayment orderNumber={orderNumber} stripeKey={stripePublishableKey()} />;
}

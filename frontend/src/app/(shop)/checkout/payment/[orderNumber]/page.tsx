import type { Metadata } from 'next';
import { Suspense } from 'react';
import { CardPayment } from '@/features/ordering';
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
  return <CardPayment orderNumber={orderNumber} />;
}

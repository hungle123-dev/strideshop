import type { Metadata } from 'next';
import { Suspense } from 'react';
import { OrderConfirmation } from '@/features/ordering';
import { t } from '@/shared/i18n';

export const metadata: Metadata = {
  title: t.confirmation.title,
  robots: { index: false, follow: false },
};

type Props = PageProps<'/checkout/confirmation/[orderNumber]'>;

/** Xác nhận đơn (WEB-11): đọc `params` trong `<Suspense>` theo Cache Components. */
export default function OrderConfirmationPage(props: Props) {
  return (
    <div className="mx-auto max-w-3xl px-4 py-8 sm:px-6 lg:py-12">
      <Suspense fallback={null}>
        <Confirmation {...props} />
      </Suspense>
    </div>
  );
}

async function Confirmation({ params }: Props) {
  const { orderNumber } = await params;
  return <OrderConfirmation orderNumber={orderNumber} />;
}

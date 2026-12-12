import type { Metadata } from 'next';
import { Suspense } from 'react';
import { OrderConfirmation } from '@/features/ordering';
import { t } from '@/shared/i18n';

export const metadata: Metadata = {
  title: t.confirmation.title,
  robots: { index: false, follow: false },
};

type Props = PageProps<'/checkout/confirmation/[orderNumber]'>;

/** Xác nhận đơn (WEB-10 bản tối giản): đọc `params` trong `<Suspense>` theo Cache Components. */
export default function OrderConfirmationPage(props: Props) {
  return (
    <div className="mx-auto max-w-2xl px-4 py-8">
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

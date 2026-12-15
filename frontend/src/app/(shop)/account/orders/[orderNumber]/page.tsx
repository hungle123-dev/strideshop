import type { Metadata } from 'next';
import { Suspense } from 'react';
import { AccountOrder } from '@/features/ordering';
import { t } from '@/shared/i18n';

export const metadata: Metadata = { title: t.orders.detailTitle };

type Props = PageProps<'/account/orders/[orderNumber]'>;

/** Chi tiết một đơn (WEB-13): đọc `params` trong `<Suspense>` theo Cache Components. */
export default function OrderPage(props: Props) {
  return (
    <Suspense fallback={null}>
      <Order {...props} />
    </Suspense>
  );
}

async function Order({ params }: Props) {
  const { orderNumber } = await params;
  return <AccountOrder orderNumber={orderNumber} />;
}

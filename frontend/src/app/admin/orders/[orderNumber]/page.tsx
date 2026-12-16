import type { Metadata } from 'next';
import { Suspense } from 'react';
import { StaffOrder } from '@/features/ordering';
import { t } from '@/shared/i18n';

export const metadata: Metadata = { title: t.orders.detailTitle };

type Props = PageProps<'/admin/orders/[orderNumber]'>;

/** Chi tiết và xử lý một đơn (WEB-16). */
export default function StaffOrderPage(props: Props) {
  return (
    <Suspense fallback={null}>
      <Order {...props} />
    </Suspense>
  );
}

async function Order({ params }: Props) {
  const { orderNumber } = await params;
  // key: sang đơn khác thì câu báo và chữ đang gõ của đơn trước không theo sang
  return <StaffOrder key={orderNumber} orderNumber={orderNumber} />;
}

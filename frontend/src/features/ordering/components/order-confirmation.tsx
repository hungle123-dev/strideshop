'use client';

import Link from 'next/link';
import { t } from '@/shared/i18n';
import { formatMoney } from '@/shared/lib/money';
import { routes } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { useOrderDetail } from '../hooks/use-checkout';

const c = t.confirmation;

/**
 * Trang xác nhận tối giản (WEB-10; WEB-11 làm đầy đủ). Đọc đơn bằng cookie `order_access` (D-10):
 * không đọc được (cookie hết 1 giờ, trình duyệt khác) thì vẫn hiện mã đơn.
 */
export function OrderConfirmation({ orderNumber }: { orderNumber: string }) {
  const order = useOrderDetail(orderNumber);

  return (
    <div className="space-y-6">
      <h1 className="font-heading text-3xl font-bold uppercase">{c.title}</h1>
      <dl className="space-y-2 rounded-lg bg-muted p-5">
        <div className="flex justify-between gap-4">
          <dt>{c.orderNumber}</dt>
          <dd className="font-mono font-semibold">{orderNumber}</dd>
        </div>
        {order.data && (
          <>
            <div className="flex justify-between gap-4">
              <dt>{c.status}</dt>
              <dd>{c.statuses[order.data.status] ?? order.data.status}</dd>
            </div>
            <div className="flex justify-between gap-4 text-lg font-semibold">
              <dt>{c.total}</dt>
              <dd>{formatMoney(order.data.total)}</dd>
            </div>
          </>
        )}
      </dl>
      {order.isPending && <p className="text-muted-foreground">{c.loading}</p>}
      {order.isError && <p className="text-muted-foreground">{c.unavailable}</p>}
      {order.data && <p>{c.email(order.data.email)}</p>}
      <Button asChild size="lg">
        <Link href={routes.home}>{c.continueShopping}</Link>
      </Button>
    </div>
  );
}

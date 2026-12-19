'use client';

import Link from 'next/link';
import { ApiError } from '@/shared/lib/api-client';
import { t } from '@/shared/i18n';
import { formatDateTime } from '@/shared/lib/date';
import { routes } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { useAccountOrder } from '../hooks/use-orders';
import type { OrderDetail } from '../lib/types';
import { CancelOrder } from './cancel-order';
import { UnpaidOrderActions } from './card-payment';
import { OrderDetails, OrderFacts } from './order-details';
import { OrderProgress } from './order-progress';

const o = t.orders;

/** Chi tiết một đơn trong khu vực tài khoản (WEB-13): phần hiển thị đơn dùng chung với trang xác nhận. */
export function AccountOrder({ orderNumber }: { orderNumber: string }) {
  const order = useAccountOrder(orderNumber);
  const notFound = order.error instanceof ApiError && order.error.status === 404;

  return (
    <div className="space-y-6">
      <Link href={routes.orders} className="inline-block text-sm underline underline-offset-4">
        {o.backToList}
      </Link>
      <h1 className="page-title">{o.detailTitle}</h1>
      {order.isPending && <p className="text-muted-foreground">{o.loading}</p>}
      {notFound && <p>{o.notFound}</p>}
      {order.isError && !notFound && (
        <div className="space-y-3">
          <p>{o.loadOneError}</p>
          <Button variant="outline" onClick={() => void order.refetch()}>
            {o.retry}
          </Button>
        </div>
      )}
      {order.isSuccess && (
        <>
          <OrderProgress status={order.data.status} />
          <OrderFacts orderNumber={orderNumber} order={order.data} />
          {order.data.refundStatus === 'PENDING' && <p>{o.refundPendingNote}</p>}
          {order.data.status === 'PENDING_PAYMENT' && (
            <div className="space-y-3">
              <p>{o.awaitingPayment}</p>
              <Button asChild>
                <Link href={routes.orderPayment(orderNumber)}>{t.confirmation.payNow}</Link>
              </Button>
              <UnpaidOrderActions orderNumber={orderNumber} />
            </div>
          )}
          <CancelOrder orderNumber={orderNumber} order={order.data} />
          <StatusHistory steps={order.data.statusHistory} />
          <OrderDetails order={order.data} />
        </>
      )}
    </div>
  );
}

/**
 * Đơn nào cũng bắt đầu ở `PENDING_PAYMENT`, kể cả COD (được xác nhận ngay sau đó), nên bước đầu ghi là
 * "Đã đặt hàng": khách COD không phải đọc "Chờ thanh toán".
 */
export function StatusHistory({ steps }: { steps: OrderDetail['statusHistory'] }) {
  return (
    <section className="panel text-sm" aria-label={o.history}>
      <h2 className="mb-3 text-base font-semibold">{o.history}</h2>
      <ol className="space-y-1">
        {steps.map((step, i) => (
          <li key={i} className="flex flex-wrap justify-between gap-x-4">
            <span>{step.status === 'PENDING_PAYMENT' ? o.placed : o.statuses[step.status]}</span>
            <time dateTime={step.at} className="text-muted-foreground">
              {formatDateTime(step.at)}
            </time>
          </li>
        ))}
      </ol>
    </section>
  );
}

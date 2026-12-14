'use client';

import { useQueryClient } from '@tanstack/react-query';
import Link from 'next/link';
import { useEffect } from 'react';
import { cartKeys } from '@/features/cart';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { useOrderDetail } from '../hooks/use-checkout';
import type { OrderDetail } from '../lib/types';
import { OrderSummary } from './order-summary';

const c = t.confirmation;

/**
 * Trang xác nhận (WEB-11). Đơn của tài khoản đọc bằng phiên đăng nhập, đơn guest bằng cookie
 * `order_access` (D-10). Không đọc được (hết 1 giờ, đã đăng xuất) thì vẫn hiện mã đơn.
 *
 * Đơn thẻ vừa trả còn `PENDING_PAYMENT` tới khi webhook tới: trang tự hỏi lại vài lần, hết lượt
 * thì mời khách tải lại hoặc quay lại nhập thẻ. Chỉ webhook (server) quyết định đơn đã trả.
 */
export function OrderConfirmation({ orderNumber }: { orderNumber: string }) {
  const queryClient = useQueryClient();
  const order = useOrderDetail(orderNumber, { pollWhilePending: true });
  const status = order.data?.status;

  // Server xóa giỏ ngay sau khi đơn chắc chắn (thẻ đã trả, COD đã đặt: D-6), trên thread riêng
  // (REV-03) nên lúc đặt xong giỏ có thể chưa xóa kịp. Tới đây thì đọc lại để mini-cart về 0.
  useEffect(() => {
    if (status === 'PAID' || status === 'CONFIRMED_COD')
      void queryClient.invalidateQueries({ queryKey: cartKeys.cart });
  }, [status, queryClient]);

  return (
    <div className="space-y-6">
      <h1 className="font-heading text-3xl font-bold uppercase">
        {(status && c.titles[status]) ?? c.title}
      </h1>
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
            <div className="flex justify-between gap-4">
              <dt>{c.paymentMethod}</dt>
              <dd>{c.paymentMethods[order.data.paymentMethod]}</dd>
            </div>
          </>
        )}
      </dl>
      {order.isPending && <p className="text-muted-foreground">{c.loading}</p>}
      {order.isError && <p className="text-muted-foreground">{c.unavailable}</p>}
      {order.data && <Details order={order.data} pollingStopped={order.pollingStopped} />}
      <Button asChild size="lg" variant={status === 'PENDING_PAYMENT' ? 'outline' : 'default'}>
        <Link href={routes.home}>{c.continueShopping}</Link>
      </Button>
    </div>
  );
}

function Details({ order, pollingStopped }: { order: OrderDetail; pollingStopped: boolean }) {
  const address = order.shippingAddress;
  const place = [address.line1, address.line2, address.ward, address.district, address.province]
    .filter(Boolean)
    .join(', ');

  return (
    <>
      <PaymentState order={order} pollingStopped={pollingStopped} />
      <p>{c.email(order.email)}</p>
      <section className="rounded-lg border p-4 text-sm" aria-label={c.deliverTo}>
        <h2 className="mb-1 font-medium">{c.deliverTo}</h2>
        <p>
          {address.fullName} · {address.phone}
        </p>
        <p className="text-muted-foreground">{place}</p>
      </section>
      <OrderSummary quote={order} isError={false} />
    </>
  );
}

function PaymentState({ order, pollingStopped }: { order: OrderDetail; pollingStopped: boolean }) {
  if (order.status === 'EXPIRED' || order.status === 'CANCELLED') {
    return (
      <div className="space-y-3" role="status">
        <p>{c.closed}</p>
        <Button asChild>
          <Link href={routes.cart}>{t.checkout.backToCart}</Link>
        </Button>
      </div>
    );
  }
  if (order.status !== 'PENDING_PAYMENT') return null;
  if (!pollingStopped) {
    return (
      <p role="status" className="text-muted-foreground">
        {c.awaitingPayment}
      </p>
    );
  }
  return (
    <div className="space-y-3" role="status">
      <p>{c.paymentNotConfirmed}</p>
      <Button asChild>
        <Link href={routes.orderPayment(order.orderNumber)}>{c.payNow}</Link>
      </Button>
    </div>
  );
}

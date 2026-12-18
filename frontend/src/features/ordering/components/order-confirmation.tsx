'use client';

import Link from 'next/link';
import { useEffect } from 'react';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { useOrderDetail } from '../hooks/use-checkout';
import { forgetDraft } from '../lib/checkout-draft';
import type { OrderDetail } from '../lib/types';
import { OrderDetails, OrderFacts } from './order-details';

const c = t.confirmation;

/**
 * Trang xác nhận (WEB-11). Đơn của tài khoản đọc bằng phiên đăng nhập, đơn guest bằng cookie
 * `order_access` (D-10). Không đọc được (hết 1 giờ, đã đăng xuất) thì vẫn hiện mã đơn.
 *
 * Đơn thẻ vừa trả còn `PENDING_PAYMENT` tới khi webhook tới: trang tự hỏi lại vài lần, hết lượt
 * thì mời khách tải lại hoặc quay lại nhập thẻ. Chỉ webhook (server) quyết định đơn đã trả.
 *
 * Giỏ không cần đọc lại ở đây: hàng rời giỏ trong cùng transaction với đơn (REV-07 Q-2), và
 * `usePlaceOrder` đã đọc lại giỏ khi đặt xong.
 */
export function OrderConfirmation({ orderNumber }: { orderNumber: string }) {
  const order = useOrderDetail(orderNumber, { pollWhilePending: true });
  const status = order.data?.status;
  // Đơn thẻ vừa trả xong: việc mua đã xong, bản nháp checkout không còn cần (REV-07, Q-3).
  useEffect(() => {
    if (status === 'PAID') forgetDraft();
  }, [status]);

  return (
    <div className="space-y-6">
      <h1 className="page-title">{(status && c.titles[status]) ?? c.title}</h1>
      <OrderFacts orderNumber={orderNumber} order={order.data} />
      {order.isPending && <p className="text-muted-foreground">{c.loading}</p>}
      {order.isError && <p className="text-muted-foreground">{c.unavailable}</p>}
      {order.data && (
        <>
          <PaymentState order={order.data} pollingStopped={order.pollingStopped} />
          <p>{c.email(order.data.email)}</p>
          <OrderDetails order={order.data} />
        </>
      )}
      <Button asChild size="lg" variant={status === 'PENDING_PAYMENT' ? 'outline' : 'default'}>
        <Link href={routes.home}>{c.continueShopping}</Link>
      </Button>
    </div>
  );
}

function PaymentState({ order, pollingStopped }: { order: OrderDetail; pollingStopped: boolean }) {
  if (order.status === 'EXPIRED' || order.status === 'CANCELLED') {
    // Chỉ đơn chưa từng trả tiền mới đưa hàng về giỏ (B-7); đơn đã trả rồi hủy thì được hoàn tiền.
    const wasPaid = order.refundStatus !== 'NONE';
    return (
      <div className="space-y-3" role="status">
        <p>{wasPaid ? c.cancelledPaid : c.closed}</p>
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

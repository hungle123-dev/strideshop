import { t } from '@/shared/i18n';
import { formatDateTime } from '@/shared/lib/date';
import type { OrderDetail } from '../lib/types';
import { OrderSummary } from './order-summary';

const o = t.orders;

/**
 * Khung mã đơn, trạng thái, cách thanh toán, và tình trạng hoàn tiền nếu đơn đã hủy sau khi trả
 * (WEB-14). Chưa đọc được đơn thì vẫn hiện mã đơn.
 */
export function OrderFacts({
  orderNumber,
  order,
  extra = [],
}: {
  orderNumber: string;
  order?: OrderDetail;
  /** Dòng thêm cho staff (WEB-16). */
  extra?: [string, string][];
}) {
  const facts: [string, string][] = order
    ? [
        [o.status, o.statuses[order.status]],
        [o.paymentMethod, o.paymentMethods[order.paymentMethod]],
        [o.placedAt, formatDateTime(order.placedAt)],
        ...(order.refundStatus === 'NONE'
          ? []
          : [[o.refund, o.refundStatuses[order.refundStatus]] as [string, string]]),
        ...extra,
      ]
    : [];
  return (
    <dl className="space-y-2 rounded-lg bg-muted p-5">
      <div className="flex justify-between gap-4">
        <dt>{o.orderNumber}</dt>
        <dd className="font-mono font-semibold">{orderNumber}</dd>
      </div>
      {facts.map(([label, value]) => (
        <div key={label} className="flex justify-between gap-4">
          <dt>{label}</dt>
          <dd className="min-w-0 text-right break-words">{value}</dd>
        </div>
      ))}
    </dl>
  );
}

/** Địa chỉ nhận, dòng hàng và tiền của đơn đã đặt. */
export function OrderDetails({ order }: { order: OrderDetail }) {
  const address = order.shippingAddress;
  const place = [address.line1, address.line2, address.ward, address.district, address.province]
    .filter(Boolean)
    .join(', ');
  return (
    <>
      <section className="rounded-lg border p-4 text-sm" aria-label={o.deliverTo}>
        <h2 className="mb-1 font-medium">{o.deliverTo}</h2>
        <p>
          {address.fullName} · {address.phone}
        </p>
        <p className="text-muted-foreground">{place}</p>
      </section>
      <OrderSummary quote={order} isError={false} />
    </>
  );
}

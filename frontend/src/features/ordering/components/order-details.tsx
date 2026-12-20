import { t } from '@/shared/i18n';
import { formatDateTime } from '@/shared/lib/date';
import type { OrderDetail } from '../lib/types';
import { OrderStatusBadge } from './order-status-badge';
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
  badge,
}: {
  orderNumber: string;
  order?: OrderDetail;
  /** Dòng thêm cho staff (WEB-16). */
  extra?: [string, string][];
  /** Tên trạng thái riêng cho staff; mặc định là tên khách thấy. */
  badge?: React.ReactNode;
}) {
  const facts: [string, React.ReactNode][] = order
    ? [
        [o.status, badge ?? <OrderStatusBadge key="status" status={order.status} />],
        [o.paymentMethod, o.paymentMethods[order.paymentMethod]],
        [o.placedAt, formatDateTime(order.placedAt)],
        ...(order.refundStatus === 'NONE'
          ? []
          : [[o.refund, o.refundStatuses[order.refundStatus]] as [string, string]]),
        ...extra,
      ]
    : [];
  return (
    <dl className="space-y-3 panel">
      <div className="flex flex-wrap justify-between gap-x-4 gap-y-1">
        <dt className="shrink-0 text-muted-foreground">{o.orderNumber}</dt>
        <dd className="font-mono font-semibold">{orderNumber}</dd>
      </div>
      {facts.map(([label, value]) => (
        <div key={label} className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1">
          <dt className="shrink-0 text-muted-foreground">{label}</dt>
          <dd className="min-w-0 wrap-anywhere sm:ml-auto sm:text-right">{value}</dd>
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
    <div className="grid items-start gap-6 lg:grid-cols-[minmax(0,1.5fr)_minmax(20rem,1fr)] lg:gap-12 admin:lg:grid-cols-1 admin:lg:gap-6">
      <section className="border-t py-5 text-sm" aria-label={o.deliverTo}>
        <h2 className="mb-2 text-base font-semibold">{o.deliverTo}</h2>
        <p>
          {address.fullName} · {address.phone}
        </p>
        <p className="text-muted-foreground">{place}</p>
      </section>
      <OrderSummary quote={order} isError={false} />
    </div>
  );
}

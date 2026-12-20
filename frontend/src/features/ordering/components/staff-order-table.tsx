import Link from 'next/link';
import { t } from '@/shared/i18n';
import { formatDateTime } from '@/shared/lib/date';
import { formatMoney } from '@/shared/lib/money';
import { routes } from '@/shared/lib/routes';
import type { StaffOrderSummary } from '../lib/types';
import { StaffStatusBadge } from './order-status-badge';

const o = t.orders;
const s = t.staff.orders;

const HEADINGS = [
  o.orderNumber,
  o.placedAt,
  s.recipient,
  s.quantity,
  s.total,
  o.paymentMethod,
  o.status,
];

/** Không có email: danh sách chỉ cần đủ để nhận ra đơn, thông tin liên hệ nằm ở chi tiết (docs/08). */
export function StaffOrderTable({ orders }: { orders: StaffOrderSummary[] }) {
  return (
    <div className="panel-table">
      <table className="orders-table w-full text-left text-sm">
        <thead className="border-b bg-muted text-xs text-muted-foreground">
          <tr>
            {HEADINGS.map((heading) => (
              <th key={heading} scope="col" className="px-4 py-3 font-medium">
                {heading}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {orders.map((order) => (
            <tr key={order.orderNumber} className="relative border-t hover:bg-muted/50">
              <td className="px-4 py-3 whitespace-nowrap">
                <Link
                  href={routes.staffOrder(order.orderNumber)}
                  // phủ cả dòng: bấm đâu trên dòng cũng mở đơn
                  className="font-semibold after:absolute after:inset-0 hover:underline"
                >
                  {order.orderNumber}
                </Link>
              </td>
              <td className="px-4 py-3 whitespace-nowrap">{formatDateTime(order.placedAt)}</td>
              <td className="px-4 py-3">{order.recipientName}</td>
              <td className="px-4 py-3 tabular-nums">{order.totalQuantity}</td>
              <td className="px-4 py-3 font-semibold whitespace-nowrap tabular-nums">
                {formatMoney(order.total)}
              </td>
              <td className="px-4 py-3">{s.paymentMethods[order.paymentMethod]}</td>
              <td className="px-4 py-3">
                <StaffStatusBadge status={order.status} />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

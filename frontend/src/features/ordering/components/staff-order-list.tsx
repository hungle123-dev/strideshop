'use client';

import Link from 'next/link';
import { useRouter, useSearchParams } from 'next/navigation';
import { useState } from 'react';
import { Pagination } from '@/shared/components/pagination';
import { t } from '@/shared/i18n';
import { formatDateTime } from '@/shared/lib/date';
import { formatMoney } from '@/shared/lib/money';
import { routes, withQuery } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { Input } from '@/shared/ui/input';
import { Label } from '@/shared/ui/label';
import { useStaffOrders } from '../hooks/use-staff-orders';
import {
  ORDER_STATUSES,
  parseStaffFilter,
  staffFilterQuery,
  type StaffOrderFilter,
} from '../lib/staff-filter';
import type { StaffOrderSummary } from '../lib/types';

const o = t.orders;
const s = t.staff.orders;

const hrefFor = (filter: StaffOrderFilter) =>
  withQuery(routes.staffOrders, staffFilterQuery(filter));

/** Mọi đơn, mới nhất trước, lọc theo trạng thái và ngày đặt (WEB-16). */
export function StaffOrderList() {
  const filter = parseStaffFilter(useSearchParams());
  const query = staffFilterQuery(filter);
  const orders = useStaffOrders(query);

  return (
    <div className="space-y-6">
      {/* key: URL đổi (Back, xóa lọc) thì các ô lấy lại giá trị theo URL */}
      <Filters key={query} filter={filter} />
      {orders.isPending && <p className="text-muted-foreground">{o.loading}</p>}
      {orders.isError && (
        <div className="space-y-3">
          <p>{o.loadError}</p>
          <Button variant="outline" onClick={() => void orders.refetch()}>
            {o.retry}
          </Button>
        </div>
      )}
      {orders.isSuccess && orders.data.content.length === 0 && (
        <div className="space-y-4 py-12 text-center">
          <p>{orders.data.totalElements > 0 ? o.emptyPage : s.empty}</p>
          {orders.data.totalElements > 0 && (
            <Button asChild variant="outline">
              <Link href={hrefFor({ ...filter, page: 1 })}>{o.backToFirstPage}</Link>
            </Button>
          )}
        </div>
      )}
      {orders.isSuccess && orders.data.content.length > 0 && (
        <>
          <p className="text-sm text-muted-foreground">{s.found(orders.data.totalElements)}</p>
          <OrderTable orders={orders.data.content} />
          <Pagination
            current={filter.page}
            total={orders.data.totalPages}
            hrefFor={(page) => hrefFor({ ...filter, page })}
          />
        </>
      )}
    </div>
  );
}

function Filters({ filter }: { filter: StaffOrderFilter }) {
  const router = useRouter();
  const [wrongOrder, setWrongOrder] = useState(false);
  const filtering = filter.status !== '' || filter.from !== '' || filter.to !== '';

  const apply = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    // form không có `page`: lọc lại thì về trang 1
    const next = parseStaffFilter({ get: (name) => form.get(name) as string | null });
    const reversed = next.from !== '' && next.to !== '' && next.from > next.to;
    setWrongOrder(reversed);
    if (!reversed) router.push(hrefFor(next));
  };

  return (
    <form noValidate onSubmit={apply} className="space-y-2">
      <div className="flex flex-wrap items-end gap-3">
        <div className="space-y-1.5">
          <Label htmlFor="staff-status">{o.status}</Label>
          <select
            id="staff-status"
            name="status"
            defaultValue={filter.status}
            className="h-9 rounded-lg border border-input bg-background px-2.5 text-base outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 md:text-sm"
          >
            <option value="">{s.allStatuses}</option>
            {ORDER_STATUSES.map((status) => (
              <option key={status} value={status}>
                {o.statuses[status]}
              </option>
            ))}
          </select>
        </div>
        <DayField name="from" label={s.from} value={filter.from} invalid={wrongOrder} />
        <DayField name="to" label={s.to} value={filter.to} invalid={wrongOrder} />
        <Button type="submit">{s.apply}</Button>
        {filtering && (
          <Button asChild variant="ghost">
            <Link href={routes.staffOrders}>{s.clear}</Link>
          </Button>
        )}
      </div>
      {wrongOrder && (
        <p role="alert" className="text-sm text-destructive">
          {s.wrongOrder}
        </p>
      )}
    </form>
  );
}

function DayField({
  name,
  label,
  value,
  invalid,
}: {
  name: string;
  label: string;
  value: string;
  invalid: boolean;
}) {
  return (
    <div className="space-y-1.5">
      <Label htmlFor={`staff-${name}`}>{label}</Label>
      <Input
        id={`staff-${name}`}
        name={name}
        type="date"
        defaultValue={value}
        aria-invalid={invalid || undefined}
      />
    </div>
  );
}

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
function OrderTable({ orders }: { orders: StaffOrderSummary[] }) {
  return (
    <div className="overflow-x-auto rounded-lg border">
      <table className="w-full min-w-3xl text-left text-sm">
        <thead className="bg-muted">
          <tr>
            {HEADINGS.map((heading) => (
              <th key={heading} scope="col" className="px-4 py-2 font-medium">
                {heading}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {orders.map((order) => (
            <tr key={order.orderNumber} className="border-t hover:bg-muted/50">
              <td className="px-4 py-3 whitespace-nowrap">
                <Link
                  href={routes.staffOrder(order.orderNumber)}
                  className="font-mono font-semibold underline underline-offset-4"
                >
                  {order.orderNumber}
                </Link>
              </td>
              <td className="px-4 py-3 whitespace-nowrap">{formatDateTime(order.placedAt)}</td>
              <td className="px-4 py-3">{order.recipientName}</td>
              <td className="px-4 py-3">{order.totalQuantity}</td>
              <td className="px-4 py-3 whitespace-nowrap">{formatMoney(order.total)}</td>
              <td className="px-4 py-3">{s.paymentMethods[order.paymentMethod]}</td>
              <td className="px-4 py-3">{o.statuses[order.status]}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

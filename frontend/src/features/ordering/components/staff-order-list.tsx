'use client';

import Link from 'next/link';
import { useRouter, useSearchParams } from 'next/navigation';
import { useState } from 'react';
import { FilterTabs } from '@/shared/components/filter-tabs';
import { Pagination } from '@/shared/components/pagination';
import { t } from '@/shared/i18n';
import { routes, withQuery } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { Input } from '@/shared/ui/input';
import { Label } from '@/shared/ui/label';
import { useStaffOrders } from '../hooks/use-staff-orders';
import { parseStaffFilter, staffFilterQuery, type StaffOrderFilter } from '../lib/staff-filter';
import type { OrderStatus } from '../lib/types';
import { STAFF_STATUSES } from './order-status-badge';
import { StaffOrderTable } from './staff-order-table';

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
    <div className="space-y-5">
      <StatusTabs filter={filter} />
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
          <StaffOrderTable orders={orders.data.content} />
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

/** Theo thứ tự việc phải làm, rồi tới đơn đã xong. */
const TABS: OrderStatus[] = [
  'CONFIRMED_COD',
  'PAID',
  'PROCESSING',
  'SHIPPED',
  'DELIVERED',
  'CANCELLED',
  'PENDING_PAYMENT',
  'EXPIRED',
];

function StatusTabs({ filter }: { filter: StaffOrderFilter }) {
  const { status: chosen } = filter;
  // trạng thái hiếm chỉ có trên URL thì vẫn phải thấy mình đang lọc theo nó
  const statuses = !chosen || TABS.includes(chosen) ? TABS : [...TABS, chosen];
  return (
    <FilterTabs
      label={s.statusTabs}
      tabs={(['', ...statuses] as const).map((status) => ({
        label: status ? STAFF_STATUSES[status] : s.allStatuses,
        href: hrefFor({ ...filter, status, page: 1 }),
        active: status === chosen,
      }))}
    />
  );
}

function Filters({ filter }: { filter: StaffOrderFilter }) {
  const router = useRouter();
  const [wrongOrder, setWrongOrder] = useState(false);
  const filtering =
    filter.status !== '' || filter.from !== '' || filter.to !== '' || filter.q !== '';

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
        {/* đổi ngày thì vẫn ở tab đang xem */}
        <input type="hidden" name="status" value={filter.status} />
        <div className="space-y-1.5">
          <Label htmlFor="staff-orders-q">{s.search}</Label>
          <Input
            id="staff-orders-q"
            name="q"
            type="search"
            defaultValue={filter.q}
            placeholder={s.searchPlaceholder}
            className="w-64"
          />
        </div>
        <DayField name="from" label={s.from} value={filter.from} invalid={wrongOrder} />
        <DayField name="to" label={s.to} value={filter.to} invalid={wrongOrder} />
        <Button type="submit" variant="outline" className="admin:h-10">
          {s.apply}
        </Button>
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

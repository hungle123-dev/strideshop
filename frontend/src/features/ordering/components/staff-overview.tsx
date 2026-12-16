'use client';

import Link from 'next/link';
import { StatLink } from '@/shared/components/stat-link';
import { t } from '@/shared/i18n';
import { routes, withQuery } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { useStaffOrders } from '../hooks/use-staff-orders';
import { STAFF_STATUSES } from './order-status-badge';
import { StaffOrderTable } from './staff-order-table';

const s = t.staff.overview;
const LATEST = 5;

/** Các trạng thái đang chờ nhân viên, theo thứ tự xử lý. */
const QUEUE = ['CONFIRMED_COD', 'PAID', 'PROCESSING', 'SHIPPED'] as const;

/**
 * Tổng quan cho nhân viên. Chưa có API thống kê, nên số đếm lấy từ `totalElements` của danh sách đã
 * lọc, cùng truy vấn (và cache) với trang danh sách.
 */
export function StaffOverview() {
  const latest = useStaffOrders('');
  return (
    <>
      <section aria-labelledby="queue" className="space-y-4">
        <h2 id="queue" className="text-lg font-semibold">
          {s.queue}
        </h2>
        <div className="grid grid-cols-2 gap-3 sm:gap-4 xl:grid-cols-4">
          {QUEUE.map((status) => (
            <QueueCount key={status} status={status} />
          ))}
        </div>
      </section>
      <section aria-labelledby="latest" className="space-y-4">
        <div className="flex items-center justify-between gap-4">
          <h2 id="latest" className="text-lg font-semibold">
            {s.latest}
          </h2>
          <Link
            href={routes.staffOrders}
            className="text-sm font-semibold underline underline-offset-4"
          >
            {s.seeAll}
          </Link>
        </div>
        {latest.isPending && <p className="text-muted-foreground">{t.orders.loading}</p>}
        {latest.isError && (
          <div className="space-y-3">
            <p>{t.orders.loadError}</p>
            <Button variant="outline" onClick={() => void latest.refetch()}>
              {t.orders.retry}
            </Button>
          </div>
        )}
        {latest.isSuccess &&
          (latest.data.content.length > 0 ? (
            <StaffOrderTable orders={latest.data.content.slice(0, LATEST)} />
          ) : (
            <p className="panel text-muted-foreground">{t.staff.orders.empty}</p>
          ))}
      </section>
    </>
  );
}

function QueueCount({ status }: { status: (typeof QUEUE)[number] }) {
  const query = `status=${status}`;
  const orders = useStaffOrders(query);
  return (
    <StatLink
      href={withQuery(routes.staffOrders, query)}
      label={STAFF_STATUSES[status]}
      value={orders.data?.totalElements ?? null}
      hint={s.hints[status]}
    />
  );
}

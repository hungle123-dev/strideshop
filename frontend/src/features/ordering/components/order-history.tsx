'use client';

import Image from 'next/image';
import Link from 'next/link';
import { useSearchParams } from 'next/navigation';
import { Pagination } from '@/shared/components/pagination';
import { t } from '@/shared/i18n';
import { formatDateTime } from '@/shared/lib/date';
import { formatMoney } from '@/shared/lib/money';
import { routes, withQuery } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { useOrders } from '../hooks/use-orders';
import type { OrderSummary } from '../lib/types';

const o = t.orders;

const hrefFor = (page: number) => withQuery(routes.orders, page === 1 ? '' : `page=${page}`);

/** `?page=` là chữ trên URL; không phải số nguyên dương thì coi như trang đầu. */
function parsePage(raw: string | null): number {
  const page = Number(raw);
  return Number.isSafeInteger(page) && page > 0 ? page : 1;
}

/** Danh sách đơn của tài khoản, mới nhất trước (WEB-13, FR-ORD-04). */
export function OrderHistory() {
  const page = parsePage(useSearchParams().get('page'));
  const orders = useOrders(page);

  if (orders.isPending) return <p className="text-muted-foreground">{o.loading}</p>;
  if (orders.isError) {
    return (
      <div className="space-y-3">
        <p>{o.loadError}</p>
        <Button variant="outline" onClick={() => void orders.refetch()}>
          {o.retry}
        </Button>
      </div>
    );
  }
  const { content, totalElements, totalPages } = orders.data;
  if (content.length === 0) {
    const pastTheEnd = totalElements > 0; // sửa tay ?page=99
    return (
      <div className="space-y-4 py-12 text-center">
        <p className="text-lg">{pastTheEnd ? o.emptyPage : o.empty}</p>
        <Button asChild>
          <Link href={pastTheEnd ? routes.orders : routes.home}>
            {pastTheEnd ? o.backToFirstPage : o.startShopping}
          </Link>
        </Button>
      </div>
    );
  }
  return (
    <>
      <ul className="space-y-3">
        {content.map((order) => (
          <OrderRow key={order.orderNumber} order={order} />
        ))}
      </ul>
      <Pagination current={page} total={totalPages} hrefFor={hrefFor} />
    </>
  );
}

function OrderRow({ order }: { order: OrderSummary }) {
  return (
    <li>
      <Link
        href={routes.order(order.orderNumber)}
        className="flex gap-4 rounded-lg border p-4 text-sm hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
      >
        <div className="relative size-16 shrink-0 overflow-hidden rounded bg-muted">
          {order.imageUrl && (
            <Image src={order.imageUrl} alt="" fill sizes="64px" className="object-cover" />
          )}
        </div>
        <div className="min-w-0 flex-1 space-y-1">
          <div className="flex flex-wrap justify-between gap-x-4">
            <span className="font-mono font-semibold">{order.orderNumber}</span>
            <span className="text-muted-foreground">{formatDateTime(order.placedAt)}</span>
          </div>
          <p className="truncate font-medium">{order.productName}</p>
          <div className="flex flex-wrap justify-between gap-x-4">
            <span className="text-muted-foreground">
              {o.itemCount(order.totalQuantity)} · {o.statuses[order.status]}
            </span>
            <span className="ml-auto font-semibold">{formatMoney(order.total)}</span>
          </div>
        </div>
      </Link>
    </li>
  );
}

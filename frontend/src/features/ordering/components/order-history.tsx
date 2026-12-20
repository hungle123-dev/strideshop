'use client';

import Image from 'next/image';
import Link from 'next/link';
import { useSearchParams } from 'next/navigation';
import { Pagination } from '@/shared/components/pagination';
import { t } from '@/shared/i18n';
import { formatDateTime } from '@/shared/lib/date';
import { formatMoney } from '@/shared/lib/money';
import { parsePage } from '@/shared/lib/pagination';
import { routes, withQuery } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { useOrders } from '../hooks/use-orders';
import type { OrderSummary } from '../lib/types';
import { OrderStatusBadge } from './order-status-badge';

const o = t.orders;

const hrefFor = (page: number) => withQuery(routes.orders, page === 1 ? '' : `page=${page}`);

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
      <div className="space-y-5 rounded-3xl bg-muted px-6 py-16 text-center">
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
        className="flex gap-4 rounded-2xl border p-4 text-sm transition-colors hover:border-foreground focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none sm:gap-5 sm:p-5"
      >
        <div className="relative size-16 shrink-0 overflow-hidden rounded-xl bg-muted sm:size-24">
          {order.imageUrl && (
            <Image
              src={order.imageUrl}
              alt=""
              fill
              sizes="(min-width: 640px) 96px, 64px"
              className="object-cover"
            />
          )}
        </div>
        <div className="min-w-0 flex-1 space-y-1">
          <div className="flex flex-wrap justify-between gap-x-4">
            <span className="font-mono font-semibold">{order.orderNumber}</span>
            <span className="text-muted-foreground">{formatDateTime(order.placedAt)}</span>
          </div>
          <p className="truncate font-medium">{order.productName}</p>
          <div className="flex flex-wrap justify-between gap-x-4">
            <span className="flex flex-wrap items-center gap-2 text-muted-foreground">
              {o.itemCount(order.totalQuantity)} <OrderStatusBadge status={order.status} />
            </span>
            <span className="ml-auto font-semibold">{formatMoney(order.total)}</span>
          </div>
        </div>
      </Link>
    </li>
  );
}

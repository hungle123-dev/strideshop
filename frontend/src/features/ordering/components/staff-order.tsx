'use client';

import Link from 'next/link';
import { t } from '@/shared/i18n';
import { ApiError } from '@/shared/lib/api-client';
import { formatDateTime } from '@/shared/lib/date';
import { routes } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { useStaffOrder } from '../hooks/use-staff-orders';
import type { StaffOrderDetail } from '../lib/types';
import { OrderDetails, OrderFacts } from './order-details';
import { StaffStatusBadge } from './order-status-badge';
import { StaffOrderActions } from './staff-order-actions';

const o = t.orders;
const s = t.staff.orders;

/** Chi tiết một đơn cho staff (WEB-16): như khách thấy, thêm liên hệ, mã vận đơn, ghi chú, nút xử lý. */
export function StaffOrder({ orderNumber }: { orderNumber: string }) {
  const detail = useStaffOrder(orderNumber);
  const notFound = detail.error instanceof ApiError && detail.error.status === 404;

  return (
    <div className="min-w-0 space-y-6 wrap-anywhere">
      <Link href={routes.staffOrders} className="inline-block text-sm underline underline-offset-4">
        {o.backToList}
      </Link>
      <h1 className="page-title">{s.orderTitle(orderNumber)}</h1>
      {detail.isPending && <p className="text-muted-foreground">{o.loading}</p>}
      {notFound && <p>{s.notFound}</p>}
      {detail.isError && !notFound && (
        <div className="space-y-3">
          <p>{o.loadOneError}</p>
          <Button variant="outline" onClick={() => void detail.refetch()}>
            {o.retry}
          </Button>
        </div>
      )}
      {/* tải lại lỗi thì vẫn giữ bản đang xem, kèm câu báo lỗi ở trên */}
      {detail.data && !notFound && (
        <>
          <StaffOrderActions orderNumber={orderNumber} detail={detail.data} />
          {/* trái: đơn có gì, giao đi đâu; phải: thông tin phụ và lịch sử */}
          <div className="grid grid-cols-1 items-start gap-6 lg:grid-cols-[minmax(0,1fr)_20rem] xl:grid-cols-[minmax(0,1fr)_24rem]">
            <div className="min-w-0 space-y-6 wrap-anywhere">
              <OrderDetails order={detail.data.order} />
            </div>
            <div className="min-w-0 space-y-6 wrap-anywhere">
              <OrderFacts
                orderNumber={orderNumber}
                order={detail.data.order}
                extra={contactAndTracking(detail.data)}
                badge={<StaffStatusBadge status={detail.data.order.status} />}
              />
              <History changes={detail.data.history} />
            </div>
          </div>
        </>
      )}
    </div>
  );
}

function contactAndTracking({ order, trackingNo }: StaffOrderDetail): [string, string][] {
  const rows: [string, string][] = [[t.account.email, order.email]];
  if (trackingNo) rows.push([s.trackingNo, trackingNo]);
  return rows;
}

/** Ghi chú khác (`picking`, mã thanh toán) là chữ máy ghi; chỉ hiện lý do hủy do nhân viên gõ. */
function History({ changes }: { changes: StaffOrderDetail['history'] }) {
  return (
    <section className="panel text-sm" aria-label={o.history}>
      <h2 className="mb-3 text-base font-semibold">{o.history}</h2>
      <ol className="space-y-2">
        {changes.map((change, i) => (
          <li key={i}>
            <div className="flex flex-wrap justify-between gap-x-4">
              <span>
                {change.status === 'PENDING_PAYMENT' ? o.placed : o.statuses[change.status]}
                {change.byStaff && <span className="text-muted-foreground"> · {s.byStaff}</span>}
              </span>
              <time dateTime={change.at} className="text-muted-foreground">
                {formatDateTime(change.at)}
              </time>
            </div>
            {change.status === 'CANCELLED' && change.byStaff && change.note && (
              <p className="break-words text-muted-foreground">{s.reasonWas(change.note)}</p>
            )}
            {change.status === 'CANCELLED' && !change.byStaff && (
              // REV-07: không phải nhân viên hủy thì là khách tự hủy (ghi chú máy ghi không hiện)
              <p className="text-muted-foreground">{s.cancelledByCustomer}</p>
            )}
          </li>
        ))}
      </ol>
    </section>
  );
}

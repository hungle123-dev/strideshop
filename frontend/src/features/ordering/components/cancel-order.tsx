'use client';

import { ApiError } from '@/shared/lib/api-client';
import { t } from '@/shared/i18n';
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogTitle,
  AlertDialogTrigger,
} from '@/shared/ui/alert-dialog';
import { Button } from '@/shared/ui/button';
import { useCancelOrder } from '../hooks/use-orders';
import type { OrderDetail, OrderStatus } from '../lib/types';

const o = t.orders;
const c = t.orders.cancel;

/**
 * Khách tự hủy được khi đơn chưa vào kho xử lý (FR-ORD-06); server vẫn là nơi quyết định. Đơn còn
 * chờ trả tiền có nút riêng (`UnpaidOrderActions`, REV-07): hủy nó là thôi mua, hàng về giỏ.
 */
const CANCELLABLE: readonly OrderStatus[] = ['PAID', 'CONFIRMED_COD'];

/**
 * Nút hủy đơn của tài khoản (WEB-14): hỏi lại trước khi hủy. Không hủy được thì nói vì sao, dựa trên
 * đơn vừa tải lại: nhân viên đã xử lý, tab khác đã hủy, hay tiền chưa rõ.
 */
export function CancelOrder({ orderNumber, order }: { orderNumber: string; order: OrderDetail }) {
  const cancel = useCancelOrder(orderNumber);
  const cancellable = CANCELLABLE.includes(order.status);
  const outcome = outcomeOf(cancel, order);

  if (!cancellable && !outcome) return null;
  return (
    <div className="space-y-3">
      {outcome && (
        <p role={outcome.ok ? 'status' : 'alert'} className={outcome.ok ? '' : 'text-destructive'}>
          {outcome.text}
        </p>
      )}
      {cancellable && (
        <AlertDialog>
          <AlertDialogTrigger asChild>
            <Button variant="outline" disabled={cancel.isPending}>
              {cancel.isPending ? c.cancelling : c.button}
            </Button>
          </AlertDialogTrigger>
          <AlertDialogContent>
            <AlertDialogTitle>{c.title}</AlertDialogTitle>
            <AlertDialogDescription>
              {c.descriptions[order.status]} {c.irreversible}
            </AlertDialogDescription>
            <AlertDialogFooter>
              <AlertDialogCancel>{c.keep}</AlertDialogCancel>
              <AlertDialogAction onClick={() => cancel.mutate()}>{c.confirm}</AlertDialogAction>
            </AlertDialogFooter>
          </AlertDialogContent>
        </AlertDialog>
      )}
    </div>
  );
}

type CancelState = Pick<ReturnType<typeof useCancelOrder>, 'isSuccess' | 'isError' | 'error'>;

/** Câu báo sau lần bấm hủy gần nhất; `undefined` khi chưa bấm hoặc đang chờ. */
function outcomeOf(
  cancel: CancelState,
  order: OrderDetail,
): { ok: boolean; text: string } | undefined {
  if (cancel.isSuccess) return { ok: true, text: c.done };
  if (!cancel.isError) return undefined;
  const error = cancel.error;
  if (error instanceof ApiError && error.status === 409) {
    // Đơn đang được tải lại; câu đổi theo trạng thái mới khi tải xong.
    if (order.status === 'CANCELLED') return { ok: true, text: c.done };
    if (!CANCELLABLE.includes(order.status)) {
      return { ok: false, text: c.tooLate(o.statuses[order.status]) };
    }
    return { ok: false, text: c.changed };
  }
  if (error instanceof ApiError && error.code === 'PAYMENT_NOT_SETTLED') {
    return { ok: false, text: c.notSettled };
  }
  return { ok: false, text: c.failed };
}

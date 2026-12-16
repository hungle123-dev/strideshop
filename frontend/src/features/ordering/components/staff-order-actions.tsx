'use client';

import { useState } from 'react';
import { t } from '@/shared/i18n';
import { ApiError } from '@/shared/lib/api-client';
import {
  AlertDialog,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogTitle,
  AlertDialogTrigger,
} from '@/shared/ui/alert-dialog';
import { Button } from '@/shared/ui/button';
import { Input } from '@/shared/ui/input';
import { Label } from '@/shared/ui/label';
import { useTransitionOrder } from '../hooks/use-staff-orders';
import { OrderProgress } from './order-progress';
import type { OrderDetail, StaffOrderDetail, StaffStep, TransitionRequest } from '../lib/types';

const o = t.orders;
const s = t.staff.orders;

/** Bước phải hỏi lại trước khi làm. */
type AskedStep = Exclude<StaffStep, 'PROCESSING'>;

/** Bước nào phải gõ thêm gì; giới hạn như `TransitionOrderRequest` ở backend. */
const INPUTS = {
  SHIPPED: { field: 'trackingNo', label: s.trackingNo, max: 64 },
  CANCELLED: { field: 'reason', label: s.reason, max: 500 },
} as const;

/**
 * Nút xử lý đơn (WEB-16). Vẽ đúng các bước server cho phép (`nextSteps`), không chép bảng chuyển trạng
 * thái sang web. Bắt đầu chuẩn bị hàng thì bấm là chạy; các bước còn lại hỏi lại vì không lùi được.
 */
export function StaffOrderActions({
  orderNumber,
  detail,
}: {
  orderNumber: string;
  detail: StaffOrderDetail;
}) {
  const transition = useTransitionOrder(orderNumber);
  const { order, nextSteps } = detail;
  const outcome = outcomeOf(transition, order);

  return (
    <section className="space-y-4 panel" aria-label={s.next}>
      <OrderProgress status={order.status} />
      {outcome && (
        <p role={outcome.ok ? 'status' : 'alert'} className={outcome.ok ? '' : 'text-destructive'}>
          {outcome.text}
        </p>
      )}
      <div>
        <h2 className="font-semibold">{s.next}</h2>
        <p className="mt-1 text-sm">
          {order.status === 'PENDING_PAYMENT'
            ? s.awaitingPayment
            : (s.nextHints[order.status] ?? s.closedHint)}
        </p>
      </div>
      {nextSteps.length > 0 && (
        <div className="flex flex-wrap gap-3">
          {nextSteps.map((to) =>
            to === 'PROCESSING' ? (
              <Button
                key={to}
                disabled={transition.isPending}
                onClick={() => transition.mutate({ from: order.status, to })}
              >
                {s.steps[to].button}
              </Button>
            ) : (
              <StepDialog
                key={to}
                to={to}
                order={order}
                disabled={transition.isPending}
                onConfirm={(request) => transition.mutate(request)}
              />
            ),
          )}
        </div>
      )}
    </section>
  );
}

/**
 * Chữ đã gõ giữ ở đây, ngoài hộp thoại: gửi lỗi thì mở lại vẫn còn.
 *
 * `seen` là đơn lúc mở hộp thoại, gửi kèm làm `from`. Trang tự tải lại ngầm khi quay về tab, nên đơn có
 * thể đổi ngay dưới hộp thoại đang mở: câu cảnh báo và thứ gửi đi phải là thứ nhân viên đã đọc, để
 * server từ chối (409) nếu nó đã cũ.
 */
function StepDialog({
  to,
  order,
  disabled,
  onConfirm,
}: {
  to: AskedStep;
  order: OrderDetail;
  disabled: boolean;
  onConfirm: (request: TransitionRequest) => void;
}) {
  const [open, setOpen] = useState(false);
  const [seen, setSeen] = useState(order);
  const [text, setText] = useState('');
  const [missing, setMissing] = useState(false);
  const input = to === 'DELIVERED' ? undefined : INPUTS[to];
  const id = `staff-step-${to}`;

  const submit = (event: React.FormEvent) => {
    event.preventDefault();
    const value = text.trim();
    if (input && !value) {
      setMissing(true);
      return;
    }
    setOpen(false);
    const step = { from: seen.status, to };
    onConfirm(input ? { ...step, [input.field]: value } : step);
  };

  return (
    <AlertDialog
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
        setMissing(false);
        if (next) setSeen(order);
      }}
    >
      <AlertDialogTrigger asChild>
        <Button variant={to === 'CANCELLED' ? 'outline' : 'default'} disabled={disabled}>
          {s.steps[to].button}
        </Button>
      </AlertDialogTrigger>
      <AlertDialogContent
        onOpenAutoFocus={(event) => {
          // có ô phải gõ thì đưa con trỏ vào đó, thay vì nút "Quay lại"
          if (!input) return;
          event.preventDefault();
          document.getElementById(id)?.focus();
        }}
      >
        <AlertDialogTitle>{s.steps[to].title}</AlertDialogTitle>
        <AlertDialogDescription>{describe(to, seen)}</AlertDialogDescription>
        <form noValidate onSubmit={submit} className="grid gap-4">
          {input && (
            <div className="space-y-1.5">
              <Label htmlFor={id}>{input.label}</Label>
              <Input
                id={id}
                value={text}
                maxLength={input.max}
                autoComplete="off"
                aria-invalid={missing || undefined}
                aria-describedby={missing ? `${id}-error` : undefined}
                onChange={(event) => {
                  setText(event.target.value);
                  setMissing(false);
                }}
              />
              {missing && (
                <p id={`${id}-error`} role="alert" className="text-sm text-destructive">
                  {t.validation.required(input.label.toLowerCase())}
                </p>
              )}
            </div>
          )}
          <AlertDialogFooter>
            <AlertDialogCancel type="button">{s.back}</AlertDialogCancel>
            <Button type="submit" variant={to === 'CANCELLED' ? 'destructive' : 'default'}>
              {s.steps[to].confirm}
            </Button>
          </AlertDialogFooter>
        </form>
      </AlertDialogContent>
    </AlertDialog>
  );
}

/** Nói trước hậu quả: tiền và hàng đi đâu. */
function describe(to: AskedStep, order: OrderDetail): string {
  if (to === 'SHIPPED') return s.shipNote;
  if (to === 'DELIVERED') return order.paymentMethod === 'COD' ? s.deliverCodNote : s.deliverNote;
  return [
    // BD-17: bấm hủy đơn đang giao là xác nhận hàng đã về, kho cộng lại ngay
    order.status === 'SHIPPED' ? s.cancelShippedNote : s.cancelNote,
    order.paymentMethod === 'CARD' ? s.cancelRefundNote : s.cancelCodNote,
    o.cancel.irreversible,
  ].join(' ');
}

type TransitionState = Pick<
  ReturnType<typeof useTransitionOrder>,
  'isSuccess' | 'isError' | 'error' | 'variables'
>;

/** Câu báo sau lần bấm gần nhất, `undefined` khi chưa bấm hoặc đang chờ; `order` là đơn vừa tải lại. */
function outcomeOf(
  { isSuccess, isError, error, variables }: TransitionState,
  order: OrderDetail,
): { ok: boolean; text: string } | undefined {
  if (!variables || !(isSuccess || isError)) return undefined;
  const done = { ok: true, text: s.movedTo(o.statuses[variables.to]) };
  if (isSuccess) return done;
  const answered = error instanceof ApiError;
  if (answered && error.status === 409) {
    return { ok: false, text: s.changedElsewhere(o.statuses[order.status]) };
  }
  // Mất mạng lúc chờ trả lời mà đơn đã ở đúng chỗ: request đã chạy, không báo hỏng.
  if (!answered && order.status === variables.to) return done;
  return { ok: false, text: s.failed };
}

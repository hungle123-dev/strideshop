import { Check } from 'lucide-react';
import { t } from '@/shared/i18n';
import { cn } from '@/shared/lib/utils';
import type { OrderStatus } from '../lib/types';

/** Đơn đang ở bước nào. Đơn hủy, hết hạn, trả hàng không đi hết đường này nên không vẽ. */
const CURRENT: Partial<Record<OrderStatus, number>> = {
  PENDING_PAYMENT: 0,
  CONFIRMED_COD: 0,
  PAID: 0,
  PROCESSING: 1,
  SHIPPED: 2,
  DELIVERED: 3,
};

export function OrderProgress({ status }: { status: OrderStatus }) {
  const current = CURRENT[status];
  if (current === undefined) return null;
  return (
    <ol aria-label={t.orders.progress} className="grid grid-cols-4 gap-2 text-xs sm:text-sm">
      {t.orders.progressSteps.map((label, i) => (
        <li
          key={label}
          aria-current={i === current ? 'step' : undefined}
          className={cn(
            'flex items-start gap-1.5 border-t-4 pt-2',
            i <= current ? 'border-foreground font-medium' : 'text-muted-foreground',
          )}
        >
          {i <= current && <Check aria-hidden className="mt-0.5 size-4 shrink-0" />}
          {label}
        </li>
      ))}
    </ol>
  );
}

import { t } from '@/shared/i18n';
import { Badge, type BadgeTone } from '@/shared/ui/badge';
import type { OrderStatus } from '../lib/types';

/** Màu theo việc còn lại: vàng chờ khách, xanh dương chờ shop, tím đang làm, xanh lá xong, đỏ dừng. */
const TONES: Record<OrderStatus, BadgeTone> = {
  PENDING_PAYMENT: 'waiting',
  CONFIRMED_COD: 'ready',
  PAID: 'ready',
  PROCESSING: 'working',
  SHIPPED: 'moving',
  DELIVERED: 'done',
  RETURN_REQUESTED: 'waiting',
  RETURNED: 'neutral',
  EXPIRED: 'neutral',
  CANCELLED: 'stopped',
};

/** Tên trạng thái cho nhân viên: đơn mới phải nói rõ tiền đã thu hay chưa. */
export const STAFF_STATUSES: Record<OrderStatus, string> = {
  ...t.orders.statuses,
  CONFIRMED_COD: t.staff.orders.newCod,
  PAID: t.staff.orders.newPaid,
};

export function StaffStatusBadge({ status }: { status: OrderStatus }) {
  return <Badge tone={TONES[status]}>{STAFF_STATUSES[status]}</Badge>;
}

export function OrderStatusBadge({ status }: { status: OrderStatus }) {
  return <Badge tone={TONES[status]}>{t.orders.statuses[status]}</Badge>;
}

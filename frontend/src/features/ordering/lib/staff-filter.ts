import { t } from '@/shared/i18n';
import { parsePage } from '@/shared/lib/pagination';
import type { OrderStatus } from './types';

/** Lọc danh sách đơn của staff (WEB-16). URL là nơi giữ: gửi link, bấm Back đều ra đúng danh sách. */
export interface StaffOrderFilter {
  status: OrderStatus | '';
  /** `yyyy-MM-dd` theo giờ Việt Nam, tính cả ngày đó; rỗng là không lọc. */
  from: string;
  to: string;
  page: number;
}

/** Thứ tự của ô chọn: theo vòng đời đơn. */
export const ORDER_STATUSES = Object.keys(t.orders.statuses) as OrderStatus[];

/** URL sửa tay được: giá trị lạ thì coi như không lọc, thay vì để API trả 400. */
export function parseStaffFilter(params: { get(name: string): string | null }): StaffOrderFilter {
  const status = params.get('status') as OrderStatus;
  return {
    status: ORDER_STATUSES.includes(status) ? status : '',
    from: parseDay(params.get('from')),
    to: parseDay(params.get('to')),
    page: parsePage(params.get('page')),
  };
}

/** Query cho cả URL trang lẫn API (cùng tên tham số); bỏ phần trống và trang 1. */
export function staffFilterQuery({ status, from, to, page }: StaffOrderFilter): string {
  const query = new URLSearchParams();
  if (status) query.set('status', status);
  if (from) query.set('from', from);
  if (to) query.set('to', to);
  if (page > 1) query.set('page', String(page));
  return query.toString();
}

/** `2026-02-31` đúng dạng nhưng không có thật: `Date` đọc ra ngày khác hoặc không đọc được. */
function parseDay(raw: string | null): string {
  if (!raw || !/^\d{4}-\d{2}-\d{2}$/.test(raw)) return '';
  const day = new Date(`${raw}T00:00:00Z`);
  return !Number.isNaN(day.getTime()) && day.toISOString().startsWith(raw) ? raw : '';
}

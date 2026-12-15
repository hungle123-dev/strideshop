import { redirect } from 'next/navigation';
import { routes } from '@/shared/lib/routes';

/** Khu vực tài khoản mới có mục đơn hàng. */
export default function AccountPage() {
  redirect(routes.orders);
}

'use client';

import Link from 'next/link';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { isAdmin } from '@/shared/lib/session';
import { useSession } from '../hooks/use-session';

/** Menu của `/admin`: nhân viên chỉ xử lý đơn, quản trị viên có thêm sản phẩm. */
export function StaffNav() {
  const session = useSession();
  return (
    <nav aria-label={t.staff.area} className="flex gap-6 text-sm font-medium">
      <Link href={routes.staffOrders} className="hover:underline">
        {t.staff.orders.title}
      </Link>
      {session.status === 'signed-in' && isAdmin(session.account) && (
        <Link href={routes.adminProducts} className="hover:underline">
          {t.staff.products.title}
        </Link>
      )}
    </nav>
  );
}

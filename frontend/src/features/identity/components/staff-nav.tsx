'use client';

import { ClipboardList, LayoutDashboard, Tags } from 'lucide-react';
import { usePathname } from 'next/navigation';
import { useEffect, useRef } from 'react';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { isAdmin } from '@/shared/lib/session';
import { useSession } from '../hooks/use-session';
import { NavLink } from './nav-link';

const LINK =
  'flex h-10 items-center gap-3 rounded-lg px-3 text-sm font-medium whitespace-nowrap text-muted-foreground hover:bg-background/60 hover:text-foreground aria-[current=page]:bg-background aria-[current=page]:font-semibold aria-[current=page]:text-foreground lg:h-9';

/** Menu của `/admin`: nhân viên chỉ xử lý đơn, quản trị viên có thêm sản phẩm. */
export function StaffNav() {
  const session = useSession();
  const nav = useRef<HTMLElement>(null);
  const path = usePathname();
  useEffect(() => {
    const menu = nav.current;
    const active = menu?.querySelector<HTMLElement>('[aria-current="page"]');
    if (!menu || !active || menu.scrollWidth <= menu.clientWidth) return;
    const item = active.getBoundingClientRect();
    const frame = menu.getBoundingClientRect();
    menu.scrollLeft += item.left - frame.left + (item.width - frame.width) / 2;
  }, [path, session.status]);
  return (
    <nav
      ref={nav}
      aria-label={t.staff.area}
      className="flex gap-1 overflow-x-auto p-2 lg:flex-col lg:p-3"
    >
      <NavLink href={routes.admin} exact className={LINK}>
        <LayoutDashboard aria-hidden className="size-4.5" strokeWidth={1.75} />
        {t.staff.overview.title}
      </NavLink>
      <NavLink href={routes.staffOrders} className={LINK}>
        <ClipboardList aria-hidden className="size-4.5" strokeWidth={1.75} />
        {t.staff.orders.title}
      </NavLink>
      {session.status === 'signed-in' && isAdmin(session.account) && (
        <NavLink href={routes.adminProducts} className={LINK}>
          <Tags aria-hidden className="size-4.5" strokeWidth={1.75} />
          {t.staff.products.title}
        </NavLink>
      )}
    </nav>
  );
}

'use client';

import { MapPin, Package } from 'lucide-react';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { NavLink } from './nav-link';

const LINK =
  'flex h-11 items-center gap-3 rounded-lg px-4 text-sm font-medium whitespace-nowrap hover:bg-muted aria-[current=page]:bg-foreground aria-[current=page]:text-background aria-[current=page]:font-semibold';

/** Menu của `/account`. */
export function AccountNav() {
  return (
    <nav aria-label={t.account.menu} className="flex gap-1 overflow-x-auto">
      <NavLink href={routes.orders} className={LINK}>
        <Package aria-hidden className="size-5" strokeWidth={1.75} />
        {t.orders.title}
      </NavLink>
      <NavLink href={routes.addresses} className={LINK}>
        <MapPin aria-hidden className="size-5" strokeWidth={1.75} />
        {t.addresses.title}
      </NavLink>
    </nav>
  );
}

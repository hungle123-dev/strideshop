'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';

/** Link menu biết trang đang mở (`aria-current`), kể cả khi đang ở trang con như chi tiết một đơn. */
export function NavLink({
  href,
  exact = false,
  ...props
}: Omit<React.ComponentProps<typeof Link>, 'href'> & { href: string; exact?: boolean }) {
  const pathname = usePathname();
  const active = pathname === href || (!exact && pathname.startsWith(`${href}/`));
  return <Link href={href} aria-current={active ? 'page' : undefined} {...props} />;
}

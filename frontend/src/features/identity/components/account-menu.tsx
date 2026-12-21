'use client';

import { ClipboardList, LogOut, MapPin, Package, Tags, User } from 'lucide-react';
import Link from 'next/link';
import { usePathname, useSearchParams } from 'next/navigation';
import { t } from '@/shared/i18n';
import { routes, withQuery } from '@/shared/lib/routes';
import { isAdmin, isStaff, type Account } from '@/shared/lib/session';
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/shared/ui/dropdown-menu';
import { useSignOut } from '../hooks/use-auth';
import { useSession } from '../hooks/use-session';
import { authLink, safeNext } from '../lib/next-path';

const ICON_BUTTON =
  'inline-flex h-10 min-w-10 items-center justify-center gap-2 rounded-full px-2 text-sm font-medium hover:bg-muted lg:px-3 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none';

/** Góc tài khoản ở header: khách thấy link đăng nhập, người đã đăng nhập thấy menu. */
export function AccountMenu() {
  const session = useSession();
  // Chưa biết là ai (cả lúc render ở server): chừa chỗ, không nháy "Đăng nhập" rồi đổi.
  if (session.status === 'unknown') return <span aria-hidden className="h-10 w-10" />;
  if (session.status === 'guest') return <SignInLink />;
  return <SignedInMenu account={session.account} />;
}

/** Chỉ vẽ ở trình duyệt (server luôn là `unknown`) nên đọc URL ở đây không cần `<Suspense>`. */
function SignInLink() {
  const pathname = usePathname();
  const search = useSearchParams();
  const onAuthPage = pathname === routes.login || pathname === routes.register;
  const next = onAuthPage ? safeNext(search.get('next')) : withQuery(pathname, search);
  return (
    <Link
      prefetch={false}
      href={authLink(routes.login, next)}
      aria-label={t.account.signIn}
      className={ICON_BUTTON}
    >
      <User className="size-5" />
      <span className="sr-only">{t.account.signIn}</span>
    </Link>
  );
}

function SignedInMenu({ account }: { account: Account }) {
  const signOut = useSignOut();
  return (
    <DropdownMenu>
      <DropdownMenuTrigger aria-label={t.account.menu} className={ICON_BUTTON}>
        <User className="size-5 fill-current" />
        <span className="sr-only">{t.account.menu}</span>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end">
        <DropdownMenuLabel className="max-w-64 truncate">{account.email}</DropdownMenuLabel>
        <DropdownMenuSeparator />
        {isStaff(account) && (
          <DropdownMenuItem asChild>
            <Link prefetch={false} href={routes.staffOrders}>
              <ClipboardList />
              {t.staff.orders.title}
            </Link>
          </DropdownMenuItem>
        )}
        {isAdmin(account) && (
          <DropdownMenuItem asChild>
            <Link prefetch={false} href={routes.adminProducts}>
              <Tags />
              {t.staff.products.title}
            </Link>
          </DropdownMenuItem>
        )}
        <DropdownMenuItem asChild>
          <Link prefetch={false} href={routes.orders}>
            <Package />
            {t.orders.title}
          </Link>
        </DropdownMenuItem>
        <DropdownMenuItem asChild>
          <Link prefetch={false} href={routes.addresses}>
            <MapPin />
            {t.addresses.title}
          </Link>
        </DropdownMenuItem>
        <DropdownMenuItem disabled={signOut.isPending} onSelect={() => signOut.mutate()}>
          <LogOut />
          {t.account.signOut}
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}

'use client';

import Link from 'next/link';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { isAdmin, isStaff } from '@/shared/lib/session';
import { Button } from '@/shared/ui/button';
import { useSession } from '../hooks/use-session';
import { AccountGate } from './account-gate';

/**
 * Cửa vào `/admin` (WEB-16): chưa đăng nhập thì sang trang đăng nhập như `/account`, đăng nhập bằng
 * tài khoản khách thì nói rõ là không có quyền. Server Next không biết vai trò (access token chỉ nằm
 * trong bộ nhớ trình duyệt) nên kiểm ở đây; dữ liệu vẫn do API giữ, sai vai trò là 403.
 */
export function StaffGate({ children }: { children: React.ReactNode }) {
  const session = useSession();
  if (session.status === 'signed-in' && !isStaff(session.account)) {
    return <Forbidden reason={t.staff.forbidden} href={routes.home} back={t.staff.backToShop} />;
  }
  return <AccountGate>{children}</AccountGate>;
}

/** Phần chỉ `ADMIN` (catalog, WEB-15), nằm bên trong `StaffGate`. Cũng chỉ để vẽ; API tự kiểm vai trò. */
export function AdminGate({ children }: { children: React.ReactNode }) {
  const session = useSession();
  if (session.status === 'signed-in' && !isAdmin(session.account)) {
    return (
      <Forbidden
        reason={t.staff.products.forbidden}
        href={routes.staffOrders}
        back={t.staff.orders.title}
      />
    );
  }
  return children;
}

function Forbidden({ reason, href, back }: { reason: string; href: string; back: string }) {
  return (
    <div className="space-y-4 py-24 text-center">
      <p className="section-title">{reason}</p>
      <Button asChild>
        <Link href={href}>{back}</Link>
      </Button>
    </div>
  );
}

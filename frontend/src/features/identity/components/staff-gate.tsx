'use client';

import Link from 'next/link';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { isStaff } from '@/shared/lib/session';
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
    return (
      <div className="space-y-4 py-12 text-center">
        <p className="text-lg">{t.staff.forbidden}</p>
        <Button asChild>
          <Link href={routes.home}>{t.staff.backToShop}</Link>
        </Button>
      </div>
    );
  }
  return <AccountGate>{children}</AccountGate>;
}

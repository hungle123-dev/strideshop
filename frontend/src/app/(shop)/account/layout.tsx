import type { Metadata } from 'next';
import { AccountGate } from '@/features/identity';

export const metadata: Metadata = { robots: { index: false, follow: false } };

/** Khu vực tài khoản (WEB-13): phải đăng nhập, mọi dữ liệu tải ở client. */
export default function AccountLayout({ children }: LayoutProps<'/account'>) {
  return (
    <div className="mx-auto max-w-3xl px-4 py-8">
      <AccountGate>{children}</AccountGate>
    </div>
  );
}

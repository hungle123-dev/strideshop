import type { Metadata } from 'next';
import { Suspense } from 'react';
import { AccountGate, AccountNav } from '@/features/identity';

export const metadata: Metadata = { robots: { index: false, follow: false } };

/** Khu vực tài khoản (WEB-13): phải đăng nhập, mọi dữ liệu tải ở client. */
export default function AccountLayout({ children }: LayoutProps<'/account'>) {
  return (
    <div className="shell grid gap-6 py-8 lg:grid-cols-[15rem_1fr] lg:gap-12 lg:py-12">
      {/* đọc đường dẫn để tô trang đang mở: cần `<Suspense>` ở route có tham số */}
      <Suspense fallback={<div className="h-11" />}>
        <AccountNav />
      </Suspense>
      <div className="max-w-3xl min-w-0">
        <AccountGate>{children}</AccountGate>
      </div>
    </div>
  );
}

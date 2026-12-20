import { ExternalLink } from 'lucide-react';
import type { Metadata } from 'next';
import Link from 'next/link';
import { Suspense } from 'react';
import { AccountMenu, StaffGate, StaffNav } from '@/features/identity';
import { Logo } from '@/shared/components/logo';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';

export const metadata: Metadata = {
  title: { default: t.staff.area, template: `%s | ${t.staff.area} StrideShop` },
  robots: { index: false, follow: false },
};

/**
 * Khu vực quản trị (WEB-16), tách hẳn khỏi shop: thanh trắng trên cùng, menu bên trái, nội dung trên nền
 * trắng; không menu danh mục, không giỏ. Màn hình nhỏ thì menu thành một hàng dưới thanh trên.
 * `data-area` đổi cỡ chữ và góc bo (globals.css).
 */
export default function AdminLayout({ children }: LayoutProps<'/admin'>) {
  return (
    <div data-area="admin" className="flex min-h-dvh flex-col bg-background">
      <header className="sticky top-0 z-40 flex h-14 items-center gap-3 border-b bg-background px-4 sm:px-6 lg:px-5 [&_a:hover]:bg-muted [&_button:hover]:bg-muted">
        <Logo href={routes.admin} className="text-xl hover:bg-transparent!" />
        <span className="hidden rounded-md bg-muted px-2 py-0.5 text-xs font-medium sm:inline">
          {t.staff.area}
        </span>
        <Link
          href={routes.home}
          aria-label={t.staff.viewShop}
          className="ml-auto inline-flex h-9 shrink-0 items-center gap-2 rounded-lg px-1 text-sm font-medium whitespace-nowrap sm:px-3"
        >
          <ExternalLink aria-hidden className="hidden size-4 sm:block" />
          <span className="sm:hidden">{t.staff.shopShort}</span>
          <span className="hidden sm:inline">{t.staff.viewShop}</span>
        </Link>
        <AccountMenu />
      </header>
      <div className="flex flex-1 flex-col lg:flex-row">
        <aside className="shrink-0 border-b bg-chrome lg:sticky lg:top-14 lg:h-[calc(100dvh-3.5rem)] lg:w-56 lg:border-r lg:border-b-0">
          {/* đọc đường dẫn để tô trang đang mở: cần `<Suspense>` ở route có tham số */}
          <Suspense fallback={<div className="h-14" />}>
            <StaffNav />
          </Suspense>
        </aside>
        <main className="mx-auto w-full max-w-[90rem] min-w-0 flex-1 px-4 py-6 sm:px-6 lg:px-10 lg:py-10">
          <StaffGate>{children}</StaffGate>
        </main>
      </div>
    </div>
  );
}

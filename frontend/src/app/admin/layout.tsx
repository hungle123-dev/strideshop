import type { Metadata } from 'next';
import Link from 'next/link';
import { AccountMenu, StaffGate } from '@/features/identity';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';

export const metadata: Metadata = { robots: { index: false, follow: false } };

/** Khu vực nhân viên (WEB-16): khung riêng, không có menu danh mục và giỏ hàng của shop. */
export default function AdminLayout({ children }: LayoutProps<'/admin'>) {
  return (
    <>
      <header className="sticky top-0 z-40 border-b bg-background">
        <div className="mx-auto flex h-16 max-w-7xl items-center gap-6 px-4">
          <Link href={routes.home} className="font-heading text-2xl font-bold uppercase">
            Stride<span className="text-brand">Shop</span>
          </Link>
          <nav aria-label={t.staff.area}>
            <Link href={routes.staffOrders} className="text-sm font-medium hover:underline">
              {t.staff.orders.title}
            </Link>
          </nav>
          <div className="flex-1" />
          <AccountMenu />
        </div>
      </header>
      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-8">
        <StaffGate>{children}</StaffGate>
      </main>
    </>
  );
}

import Link from 'next/link';
import { Suspense } from 'react';
import { MiniCart } from '@/features/cart';
import { CategoryMenu } from '@/features/catalog/server';
import { AccountMenu } from '@/features/identity';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';

/** Khung shop: header (logo, menu danh mục WEB-02, tài khoản WEB-12, mini-cart CART-02), nội dung, footer. */
export default function ShopLayout({ children }: LayoutProps<'/'>) {
  return (
    <>
      <header className="sticky top-0 z-40 border-b bg-background/95 backdrop-blur">
        <div className="mx-auto flex h-16 max-w-7xl items-center gap-2 px-4 md:gap-6">
          {/* Hamburger (mobile) đứng trước logo; trên desktop logo lên đầu, mega menu theo sau. */}
          <Suspense fallback={null}>
            <CategoryMenu />
          </Suspense>
          <Link
            href={routes.home}
            className="font-heading text-2xl font-bold tracking-tight uppercase md:order-first"
          >
            Stride<span className="text-brand">Shop</span>
          </Link>
          <div className="flex-1" />
          <AccountMenu />
          <MiniCart />
        </div>
      </header>
      <main className="flex-1">{children}</main>
      <footer className="mt-16 border-t bg-muted/40">
        <div className="mx-auto flex max-w-7xl flex-col gap-2 px-4 py-10 text-sm text-muted-foreground sm:flex-row sm:justify-between">
          <p>{t.site.footerNote}</p>
          <p>{t.site.footerDisclaimer}</p>
        </div>
      </footer>
    </>
  );
}

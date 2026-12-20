import { Suspense } from 'react';
import { MiniCart, WishlistLink, WishlistProvider } from '@/features/cart';
import { CategoryMenu } from '@/features/catalog/server';
import { AccountMenu } from '@/features/identity';
import { SearchBox } from '@/features/search';
import { Logo } from '@/shared/components/logo';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { shippingTerms } from '@/shared/lib/shipping-policy.server';
import { ShopFooter } from './shop-footer';

/**
 * Khung shop: header (logo, menu danh mục WEB-02, ô tìm kiếm SRCH-03, tài khoản WEB-12, mini-cart
 * CART-02). Ô tìm kiếm mở rộng khi nhận focus.
 */
export default function ShopLayout({ children }: LayoutProps<'/'>) {
  return (
    <WishlistProvider>
      <header className="sticky top-0 z-40 border-b bg-background">
        <div className="relative shell flex h-14 items-center md:h-18 md:gap-2">
          {/* Hamburger (mobile) đứng trước logo; trên desktop logo lên đầu, mega menu theo sau. */}
          <Suspense fallback={null}>
            <CategoryMenu />
          </Suspense>
          <Logo
            href={routes.home}
            className="mr-auto text-lg max-[360px]:text-base md:order-first md:text-2xl"
          />
          <div className="hidden md:mr-auto md:block" />
          <SearchBox className="header-search" />
          <WishlistLink />
          <AccountMenu />
          <MiniCart />
        </div>
      </header>
      <main className="flex-1">{children}</main>
      <p className="mt-12 px-4 text-center text-xs text-muted-foreground">
        <Suspense fallback={t.site.announcement(null)}>
          <Announcement />
        </Suspense>
      </p>
      <Suspense fallback={null}>
        <ShopFooter />
      </Suspense>
    </WishlistProvider>
  );
}

/** Mức miễn phí giao hàng đúng như server tính (REV-07, U-12); server chưa trả lời thì câu không số. */
async function Announcement() {
  const terms = await shippingTerms();
  return t.site.announcement(terms?.freeFrom ?? null);
}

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
 * CART-02), nội dung, footer. Mobile không đủ chỗ cho ô tìm kiếm trên một hàng: nó xuống hàng thứ hai,
 * rộng hết màn hình.
 */
export default function ShopLayout({ children }: LayoutProps<'/'>) {
  return (
    <WishlistProvider>
      <p className="bg-ink px-4 py-2 text-center text-xs text-ink-foreground sm:text-sm">
        <Suspense fallback={t.site.announcement(null)}>
          <Announcement />
        </Suspense>
      </p>
      <header className="sticky top-0 z-40 border-b bg-background">
        <div className="shell flex flex-wrap items-center pb-3 min-[380px]:gap-x-2 md:h-16 md:flex-nowrap md:pb-0 lg:h-18 lg:gap-3">
          {/* Hamburger (mobile) đứng trước logo; trên desktop logo lên đầu, mega menu theo sau. */}
          <Suspense fallback={null}>
            <CategoryMenu />
          </Suspense>
          <Logo href={routes.home} className="max-[380px]:text-base md:order-first lg:mr-auto" />
          <div className="h-16 flex-1 md:h-auto" />
          <SearchBox className="order-last w-full md:order-none md:w-44 lg:w-52" />
          <WishlistLink />
          <AccountMenu />
          <MiniCart />
        </div>
      </header>
      <main className="flex-1">{children}</main>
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

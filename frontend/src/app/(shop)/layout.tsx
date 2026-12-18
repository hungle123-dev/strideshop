import { Suspense } from 'react';
import { MiniCart } from '@/features/cart';
import { CategoryMenu } from '@/features/catalog/server';
import { AccountMenu } from '@/features/identity';
import { Logo } from '@/shared/components/logo';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { shippingTerms } from '@/shared/lib/shipping-policy.server';
import { ShopFooter } from './shop-footer';

/** Khung shop: header (logo, menu danh mục WEB-02, tài khoản WEB-12, mini-cart CART-02), nội dung, footer. */
export default function ShopLayout({ children }: LayoutProps<'/'>) {
  return (
    <>
      <p className="border-b px-4 py-2 text-center text-xs sm:text-sm">
        <Suspense fallback={t.site.announcement(null)}>
          <Announcement />
        </Suspense>
      </p>
      <header className="sticky top-0 z-40 bg-background/95 backdrop-blur">
        <div className="shell flex h-16 items-center gap-2 lg:h-18 lg:gap-8">
          {/* Hamburger (mobile) đứng trước logo; trên desktop logo lên đầu, mega menu theo sau. */}
          <Suspense fallback={null}>
            <CategoryMenu />
          </Suspense>
          <Logo href={routes.home} className="md:order-first" />
          <div className="flex-1" />
          <AccountMenu />
          <MiniCart />
        </div>
      </header>
      <main className="flex-1">{children}</main>
      <Suspense fallback={null}>
        <ShopFooter />
      </Suspense>
    </>
  );
}

/** Mức miễn phí giao hàng đúng như server tính (REV-07, U-12); server chưa trả lời thì câu không số. */
async function Announcement() {
  const terms = await shippingTerms();
  return t.site.announcement(terms?.freeFrom ?? null);
}

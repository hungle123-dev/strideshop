import Link from 'next/link';
import { Suspense } from 'react';
import { CategoryMenu } from './CategoryMenu';
import { MiniCart } from './MiniCart';

/** Header của shop: logo chữ, menu danh mục (WEB-02), mini-cart (CART-02). */
export function Header() {
  return (
    <header className="sticky top-0 z-40 border-b bg-background/95 backdrop-blur">
      <div className="mx-auto flex h-16 max-w-7xl items-center gap-2 px-4 md:gap-6">
        {/* Hamburger (mobile) đứng trước logo; trên desktop logo lên đầu, mega menu theo sau. */}
        <Suspense fallback={null}>
          <CategoryMenu />
        </Suspense>
        <Link
          href="/"
          className="font-heading text-2xl font-bold tracking-tight uppercase md:order-first"
        >
          Stride<span className="text-brand">Shop</span>
        </Link>
        <div className="flex-1" />
        <MiniCart />
      </div>
    </header>
  );
}

import { ShoppingBag } from 'lucide-react';
import Link from 'next/link';

/** Header của shop: logo chữ, chỗ cho menu danh mục (WEB-02), icon giỏ (mini-cart ở CART-02). */
export function Header({ nav }: { nav?: React.ReactNode }) {
  return (
    <header className="sticky top-0 z-40 border-b bg-background/95 backdrop-blur">
      <div className="mx-auto flex h-16 max-w-7xl items-center gap-6 px-4">
        <Link href="/" className="font-heading text-2xl font-bold tracking-tight uppercase">
          Stride<span className="text-brand">Shop</span>
        </Link>
        <nav aria-label="Danh mục" className="flex flex-1 items-center">
          {nav}
        </nav>
        <Link
          href="/cart"
          aria-label="Giỏ hàng"
          className="inline-flex size-10 items-center justify-center rounded-full hover:bg-muted"
        >
          <ShoppingBag className="size-5" />
        </Link>
      </div>
    </header>
  );
}

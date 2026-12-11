'use client';

import { ShoppingBag } from 'lucide-react';
import Link from 'next/link';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { useCartCount } from '../hooks/use-cart';

/** Icon giỏ có số lượng trong header (FR-CART-06, OBS-02, OBS-25): client component riêng. */
export function MiniCart() {
  const { data: count = 0 } = useCartCount();

  return (
    <Link
      href={routes.cart}
      aria-label={t.cart.label(count)}
      className="relative inline-flex size-10 items-center justify-center rounded-full hover:bg-muted"
    >
      <ShoppingBag className="size-5" />
      {count > 0 && (
        <span
          aria-hidden
          data-testid="cart-count"
          className="absolute -top-0.5 -right-0.5 flex min-w-5 items-center justify-center rounded-full bg-brand px-1 text-xs font-bold text-brand-foreground"
        >
          {count > 99 ? '99+' : count}
        </span>
      )}
    </Link>
  );
}

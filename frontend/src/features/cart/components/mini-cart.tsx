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
      prefetch={false}
      href={routes.cart}
      aria-label={t.cart.label(count)}
      className="relative inline-flex h-10 min-w-10 items-center justify-center gap-2 rounded-full px-2 text-sm font-medium hover:bg-muted lg:px-3"
    >
      <ShoppingBag className="size-5" />
      <span className="sr-only">{t.cart.title}</span>
      {count > 0 && (
        <span
          aria-hidden
          data-testid="cart-count"
          className="absolute -top-0.5 left-5 flex min-w-5 items-center justify-center rounded-full bg-foreground px-1 text-xs font-semibold text-background"
        >
          {count > 99 ? '99+' : count}
        </span>
      )}
    </Link>
  );
}

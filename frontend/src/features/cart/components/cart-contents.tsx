'use client';

import Link from 'next/link';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { Button } from '@/shared/ui/button';
import { useCart, useUpdateCartLine } from '../hooks/use-cart';
import { CartLineItem } from './cart-line-item';
import { CartSummary } from './cart-summary';

/** Nội dung trang giỏ (CART-02): tải giỏ ở client, các trạng thái đang tải / lỗi / trống / có hàng. */
export function CartContents() {
  const { data: cart, isPending, isError, refetch } = useCart();
  const update = useUpdateCartLine();

  if (isPending) return <p className="text-muted-foreground">{t.cart.loading}</p>;
  if (isError) {
    return (
      <div className="space-y-3">
        <p>{t.cart.loadError}</p>
        <Button variant="outline" onClick={() => void refetch()}>
          {t.cart.retry}
        </Button>
      </div>
    );
  }
  if (cart.lines.length === 0) {
    return (
      <div className="space-y-4 py-12 text-center">
        <p className="text-lg">{t.cart.empty}</p>
        <Button asChild>
          <Link href={routes.home}>{t.cart.continueShopping}</Link>
        </Button>
      </div>
    );
  }

  return (
    <div className="grid gap-8 md:grid-cols-[1fr_18rem]">
      <ul className="divide-y border-y" aria-busy={update.isPending}>
        {cart.lines.map((line) => (
          <CartLineItem
            key={line.skuId}
            line={line}
            maxQuantity={cart.maxQuantityPerLine}
            disabled={update.isPending}
            onQuantity={(quantity) => update.mutate({ skuId: line.skuId, quantity })}
            onRemove={() => update.mutate({ skuId: line.skuId, quantity: null })}
          />
        ))}
      </ul>
      <CartSummary cart={cart} />
    </div>
  );
}

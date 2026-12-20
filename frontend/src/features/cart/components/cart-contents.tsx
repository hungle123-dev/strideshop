'use client';

import { ShoppingBag } from 'lucide-react';
import Link from 'next/link';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { Button } from '@/shared/ui/button';
import { useCart, useUpdateCartLine } from '../hooks/use-cart';
import { CartLineItem } from './cart-line-item';
import { CartSummary } from './cart-summary';
import type { ShippingPolicy } from '@/shared/lib/shipping-policy.server';

/** Nội dung trang giỏ (CART-02): tải giỏ ở client, các trạng thái đang tải / lỗi / trống / có hàng. */
export function CartContents({ shipping }: { shipping: ShippingPolicy | null }) {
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
      <div className="flex min-h-[52vh] flex-col items-center justify-center gap-5 px-6 py-16 text-center">
        <ShoppingBag aria-hidden className="size-12" strokeWidth={1.25} />
        <p className="section-title">{t.cart.empty}</p>
        <Button asChild>
          <Link href={routes.home}>{t.cart.continueShopping}</Link>
        </Button>
      </div>
    );
  }

  return (
    <div className="grid grid-cols-1 gap-8 lg:grid-cols-[minmax(0,1.5fr)_minmax(20rem,1fr)] lg:gap-12">
      {cart.restored && (
        // REV-08: hàng của đơn chưa trả vừa về giỏ, có khi lúc khách không xem (hết hạn)
        <p role="status" className="rounded-2xl bg-muted p-4 text-sm lg:col-span-2">
          {t.cart.restored(cart.restored.orderNumber)}
          {cart.restored.capped && ` ${t.cart.restoredCapped(cart.maxQuantityPerLine)}`}
        </p>
      )}
      <ul className="divide-y border-y" aria-busy={update.isPending}>
        {cart.lines.map((line) => (
          <CartLineItem
            key={line.skuId}
            line={line}
            disabled={update.isPending}
            onQuantity={(quantity) => update.mutate({ skuId: line.skuId, quantity })}
            onRemove={() => update.mutate({ skuId: line.skuId, quantity: null })}
          />
        ))}
      </ul>
      <CartSummary cart={cart} shipping={shipping} />
    </div>
  );
}

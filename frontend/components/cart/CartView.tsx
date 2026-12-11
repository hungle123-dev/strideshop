'use client';

import { Trash2 } from 'lucide-react';
import Image from 'next/image';
import Link from 'next/link';
import { Button } from '@/components/ui/button';
import { useCart, useUpdateCartLine } from '@/hooks/useCart';
import type { CartLine } from '@/lib/api/types';
import { formatMoney } from '@/lib/money';

const MAX_QUANTITY = 5; // BD-06: tối đa 5 mỗi SKU

export function CartView() {
  const { data: cart, isPending, isError, refetch } = useCart();
  const update = useUpdateCartLine();

  if (isPending) return <p className="text-muted-foreground">Đang tải giỏ hàng…</p>;
  if (isError) {
    return (
      <div className="space-y-3">
        <p>Không tải được giỏ hàng.</p>
        <Button variant="outline" onClick={() => void refetch()}>
          Thử lại
        </Button>
      </div>
    );
  }
  if (cart.lines.length === 0) {
    return (
      <div className="space-y-4 py-12 text-center">
        <p className="text-lg">Giỏ hàng của bạn đang trống.</p>
        <Button asChild>
          <Link href="/">Tiếp tục mua sắm</Link>
        </Button>
      </div>
    );
  }

  const unavailable = cart.lines.some((line) => !line.available);

  return (
    <div className="grid gap-8 md:grid-cols-[1fr_18rem]">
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

      <aside className="h-fit space-y-4 rounded-lg bg-muted p-5" aria-label="Tóm tắt đơn">
        <dl className="space-y-1">
          <div className="flex justify-between gap-4 text-sm text-muted-foreground">
            <dt>Số sản phẩm</dt>
            <dd>{cart.totalQuantity}</dd>
          </div>
          <div className="flex justify-between gap-4 text-lg font-semibold">
            <dt>Tạm tính</dt>
            <dd>{cart.subtotal ? formatMoney(cart.subtotal) : '—'}</dd>
          </div>
        </dl>
        <p className="text-sm text-muted-foreground">Phí vận chuyển tính ở bước thanh toán.</p>
        {unavailable && (
          <p className="text-sm text-sale">Có sản phẩm không còn bán, hãy xóa khỏi giỏ.</p>
        )}
      </aside>
    </div>
  );
}

function CartLineItem({
  line,
  disabled,
  onQuantity,
  onRemove,
}: {
  line: CartLine;
  disabled: boolean;
  onQuantity: (quantity: number) => void;
  onRemove: () => void;
}) {
  const name = line.productName ?? 'Sản phẩm không còn bán';
  const href =
    line.productSlug && line.colorwayCode ? `/p/${line.productSlug}/${line.colorwayCode}` : null;
  const onSale = line.unitPrice && line.listPrice && line.unitPrice.amount < line.listPrice.amount;

  return (
    <li className="flex gap-4 py-4">
      <div className="relative size-24 shrink-0 overflow-hidden rounded bg-muted">
        {line.imageUrl && (
          <Image src={line.imageUrl} alt="" fill sizes="96px" className="object-cover" />
        )}
      </div>
      <div className="flex flex-1 flex-col gap-1">
        <div className="flex justify-between gap-4">
          <p className="font-medium">
            {href ? (
              <Link href={href} className="hover:underline">
                {name}
              </Link>
            ) : (
              name
            )}
          </p>
          {line.lineTotal && <p className="font-medium">{formatMoney(line.lineTotal)}</p>}
        </div>
        {line.available ? (
          <>
            <p className="text-sm text-muted-foreground">
              {line.colorName} · Size {line.sizeLabel}
            </p>
            {line.unitPrice && (
              <p className="text-sm">
                <span className={onSale ? 'text-sale' : undefined}>
                  {formatMoney(line.unitPrice)}
                </span>
                {onSale && line.listPrice && (
                  <s className="ml-2 text-muted-foreground">
                    <span className="sr-only">Giá gốc </span>
                    {formatMoney(line.listPrice)}
                  </s>
                )}
              </p>
            )}
          </>
        ) : (
          <p className="text-sm text-sale">Sản phẩm này đã ngừng bán.</p>
        )}
        <div className="mt-auto flex items-center gap-3 pt-2">
          {line.available && (
            <label className="flex items-center gap-2 text-sm">
              Số lượng
              <select
                className="rounded border bg-background px-2 py-1"
                value={line.quantity}
                disabled={disabled}
                onChange={(e) => onQuantity(Number(e.target.value))}
              >
                {Array.from({ length: MAX_QUANTITY }, (_, i) => i + 1).map((n) => (
                  <option key={n} value={n}>
                    {n}
                  </option>
                ))}
              </select>
            </label>
          )}
          <Button
            variant="ghost"
            size="sm"
            disabled={disabled}
            onClick={onRemove}
            aria-label={`Xóa ${name} khỏi giỏ`}
          >
            <Trash2 />
            Xóa
          </Button>
        </div>
      </div>
    </li>
  );
}

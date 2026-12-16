'use client';

import { Trash2 } from 'lucide-react';
import Image from 'next/image';
import Link from 'next/link';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { formatMoney } from '@/shared/lib/money';
import { Button } from '@/shared/ui/button';
import { Select } from '@/shared/ui/select';
import type { CartLine } from '../lib/types';

/**
 * Một dòng giỏ: ảnh, tên, màu, size, giá, chọn số lượng, xóa. Dòng đã ngừng bán chỉ còn nút xóa.
 * Kho không đủ cho số lượng đang chọn (`stock` là `SHORT`/`OUT`, CART-03) thì báo ngay dưới dòng.
 */
export function CartLineItem({
  line,
  maxQuantity,
  disabled,
  onQuantity,
  onRemove,
}: {
  line: CartLine;
  maxQuantity: number;
  disabled: boolean;
  onQuantity: (quantity: number) => void;
  onRemove: () => void;
}) {
  const name = line.productName ?? t.cart.unavailableName;
  const href =
    line.productSlug && line.colorwayCode
      ? routes.product(line.productSlug, line.colorwayCode)
      : null;
  const onSale = line.unitPrice && line.listPrice && line.unitPrice.amount < line.listPrice.amount;

  return (
    <li className="flex gap-4 py-6 sm:gap-6">
      <div className="relative size-24 shrink-0 overflow-hidden rounded-xl bg-muted sm:size-36">
        {line.imageUrl && (
          <Image src={line.imageUrl} alt="" fill sizes="144px" className="object-cover" />
        )}
      </div>
      <div className="flex flex-1 flex-col gap-1">
        <div className="flex justify-between gap-4">
          <p className="font-semibold">
            {href ? (
              <Link href={href} className="hover:underline">
                {name}
              </Link>
            ) : (
              name
            )}
          </p>
          {line.lineTotal && (
            <p className="font-semibold whitespace-nowrap">{formatMoney(line.lineTotal)}</p>
          )}
        </div>
        {line.available ? (
          <>
            <p className="text-sm text-muted-foreground">
              {t.cart.colorAndSize(line.colorName, line.sizeLabel)}
            </p>
            {line.unitPrice && (
              <p className="text-sm">
                <span className={onSale ? 'text-sale' : undefined}>
                  {formatMoney(line.unitPrice)}
                </span>
                {onSale && line.listPrice && (
                  <s className="ml-2 text-muted-foreground">
                    <span className="sr-only">{t.product.originalPrice}</span>
                    {formatMoney(line.listPrice)}
                  </s>
                )}
              </p>
            )}
          </>
        ) : (
          <p className="text-sm text-sale">{t.cart.unavailableLine}</p>
        )}
        {(line.stock === 'SHORT' || line.stock === 'OUT') && (
          <p className="text-sm font-medium text-sale" role="alert">
            {t.cart.stock[line.stock]}
          </p>
        )}
        <div className="mt-auto flex items-center gap-3 pt-2">
          {line.available && (
            <label className="flex items-center gap-2 text-sm">
              {t.cart.quantity}
              <Select
                className="w-20"
                value={line.quantity}
                disabled={disabled}
                onChange={(e) => onQuantity(Number(e.target.value))}
              >
                {Array.from({ length: maxQuantity }, (_, i) => i + 1).map((n) => (
                  <option key={n} value={n}>
                    {n}
                  </option>
                ))}
              </Select>
            </label>
          )}
          <Button
            variant="ghost"
            size="sm"
            disabled={disabled}
            onClick={onRemove}
            aria-label={t.cart.removeLine(name)}
          >
            <Trash2 />
            {t.cart.remove}
          </Button>
        </div>
      </div>
    </li>
  );
}

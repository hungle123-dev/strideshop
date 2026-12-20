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
  disabled,
  onQuantity,
  onRemove,
}: {
  line: CartLine;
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
      <div className="relative size-16 shrink-0 overflow-hidden rounded-xl bg-muted sm:size-36">
        {line.imageUrl && (
          <Image src={line.imageUrl} alt="" fill sizes="144px" className="object-cover" />
        )}
      </div>
      <div className="flex min-w-0 flex-1 flex-col gap-1 wrap-anywhere">
        <div className="flex flex-col gap-1 sm:flex-row sm:justify-between sm:gap-4">
          <p className="font-semibold">
            {href ? (
              <Link href={href} className="hover:underline">
                {name}
              </Link>
            ) : (
              name
            )}
          </p>
          {line.quantity > 1 && line.lineTotal && (
            <p className="font-semibold">
              {t.cart.lineTotal} {formatMoney(line.lineTotal)}
            </p>
          )}
        </div>
        {line.available ? (
          <>
            <p className="text-sm text-muted-foreground">
              {t.cart.colorAndSize(line.colorName, line.sizeLabel)}
            </p>
            {line.unitPrice && (
              <p className="text-sm">
                {line.quantity > 1 && t.cart.unitPrice + ' '}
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
        {line.stock === 'SHORT' && (
          <p className="text-sm font-medium text-sale" role="alert">
            {t.cart.stock.SHORT(line.maxQuantity)}
          </p>
        )}
        {line.stock === 'OUT' && (
          <p className="text-sm font-medium text-sale" role="alert">
            {t.cart.stock.OUT}
          </p>
        )}
        <div className="mt-auto flex flex-wrap items-center gap-2 pt-2">
          {line.available && (
            <label className="flex flex-wrap items-center gap-2 text-sm whitespace-nowrap">
              {t.cart.quantity}
              <Select
                className="w-20"
                value={line.quantity}
                disabled={disabled}
                onChange={(e) => onQuantity(Number(e.target.value))}
              >
                {quantityChoices(line).map((n) => (
                  <option key={n} value={n} disabled={n > Math.max(line.maxQuantity, 1)}>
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

/**
 * Chọn được tới số còn bán (REV-07, Q-4): khách biết giới hạn trước khi chọn, không phải sau. Số
 * đang có trong giỏ mà vượt giới hạn vẫn hiện, để ô chọn không nói sai số khách đã chọn.
 */
function quantityChoices(line: CartLine): number[] {
  const max = Math.max(line.maxQuantity, 1);
  const choices = Array.from({ length: max }, (_, i) => i + 1);
  return line.quantity > max ? [...choices, line.quantity] : choices;
}

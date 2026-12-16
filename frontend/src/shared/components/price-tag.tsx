import { t } from '@/shared/i18n';
import { formatMoney } from '@/shared/lib/money';
import { cn } from '@/shared/lib/utils';
import type { Price } from '@/shared/lib/api-types';

/** Giá: có sale thì giá sale màu đỏ, giá gốc gạch, % giảm (docs/07 §4). */
export function PriceTag({ price, className }: { price: Price; className?: string }) {
  if (!price.sale) {
    return <p className={cn('font-semibold', className)}>{formatMoney(price.list)}</p>;
  }
  return (
    <p className={cn('flex flex-wrap items-baseline gap-x-2', className)}>
      <span className="font-semibold text-sale">{formatMoney(price.sale)}</span>
      <s className="text-sm text-muted-foreground">
        <span className="sr-only">{t.product.originalPrice}</span>
        {formatMoney(price.list)}
      </s>
      {price.discountPercent != null && (
        <span className="text-sm font-medium text-sale">-{price.discountPercent}%</span>
      )}
    </p>
  );
}

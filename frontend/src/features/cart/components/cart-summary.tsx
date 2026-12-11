import { t } from '@/shared/i18n';
import { formatMoney } from '@/shared/lib/money';
import type { Cart } from '../lib/types';

/** Khối tóm tắt: số sản phẩm, tạm tính, ghi chú phí vận chuyển, cảnh báo dòng ngừng bán. */
export function CartSummary({ cart }: { cart: Cart }) {
  const hasUnavailable = cart.lines.some((line) => !line.available);
  return (
    <aside className="h-fit space-y-4 rounded-lg bg-muted p-5" aria-label={t.cart.summary}>
      <dl className="space-y-1">
        <div className="flex justify-between gap-4 text-sm text-muted-foreground">
          <dt>{t.cart.itemCount}</dt>
          <dd>{cart.totalQuantity}</dd>
        </div>
        <div className="flex justify-between gap-4 text-lg font-semibold">
          <dt>{t.cart.subtotal}</dt>
          <dd>{cart.subtotal ? formatMoney(cart.subtotal) : '—'}</dd>
        </div>
      </dl>
      <p className="text-sm text-muted-foreground">{t.cart.shippingNote}</p>
      {hasUnavailable && <p className="text-sm text-sale">{t.cart.hasUnavailable}</p>}
    </aside>
  );
}

import Link from 'next/link';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { formatMoney } from '@/shared/lib/money';
import type { Cart } from '../lib/types';

/**
 * Khối tóm tắt: số sản phẩm, tạm tính, ghi chú phí vận chuyển, cảnh báo, nút "Thanh toán" (WEB-10).
 * Còn dòng ngừng bán hoặc dòng kho không đủ (CART-03) thì chưa cho thanh toán: đặt cũng sẽ bị từ
 * chối. Kho đủ lúc xem giỏ vẫn có thể thiếu lúc đặt; khi đó checkout đưa khách về đây.
 */
export function CartSummary({ cart }: { cart: Cart }) {
  const hasUnavailable = cart.lines.some((line) => !line.available);
  const hasShortage = cart.lines.some((line) => line.stock === 'SHORT' || line.stock === 'OUT');
  const canCheckout = !hasUnavailable && !hasShortage;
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
      {hasShortage && <p className="text-sm text-sale">{t.cart.hasShortage}</p>}
      {canCheckout ? (
        <Button asChild size="lg" className="w-full">
          <Link href={routes.checkout}>{t.cart.checkout}</Link>
        </Button>
      ) : (
        <Button size="lg" className="w-full" disabled>
          {t.cart.checkout}
        </Button>
      )}
    </aside>
  );
}

import { Truck } from 'lucide-react';
import Link from 'next/link';
import { useSession } from '@/features/identity';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { formatMoney } from '@/shared/lib/money';
import type { ShippingPolicy } from '@/shared/lib/shipping-policy.server';
import type { Cart } from '../lib/types';

/**
 * Khối tóm tắt: số sản phẩm, tạm tính, ghi chú phí vận chuyển, cảnh báo, nút "Thanh toán" (WEB-10).
 * Còn dòng ngừng bán hoặc dòng kho không đủ (CART-03) thì chưa cho thanh toán: đặt cũng sẽ bị từ
 * chối. Kho đủ lúc xem giỏ vẫn có thể thiếu lúc đặt; khi đó checkout đưa khách về đây.
 */
export function CartSummary({ cart, shipping }: { cart: Cart; shipping: ShippingPolicy | null }) {
  const session = useSession();
  const member = session.status === 'signed-in';
  const hasUnavailable = cart.lines.some((line) => !line.available);
  const hasShortage = cart.lines.some((line) => line.stock === 'SHORT' || line.stock === 'OUT');
  const canCheckout = !hasUnavailable && !hasShortage;
  return (
    <aside
      className="h-fit space-y-5 border bg-muted p-4 sm:p-6 lg:sticky lg:top-24"
      aria-label={t.cart.summary}
    >
      {member ? (
        <ShippingProgress text={t.cart.freeShippingMember} percent={100} />
      ) : shipping && cart.subtotal && session.status !== 'unknown' ? (
        <GuestShipping subtotal={cart.subtotal} freeFrom={shipping.freeThreshold.amount} />
      ) : (
        <p className="text-sm text-muted-foreground">{t.cart.shippingNote}</p>
      )}
      <dl className="space-y-2">
        <div className="flex justify-between gap-4 text-sm text-muted-foreground">
          <dt>{t.cart.itemCount}</dt>
          <dd>{cart.totalQuantity}</dd>
        </div>
        <div className="flex justify-between gap-4 text-lg font-semibold">
          <dt>{t.cart.subtotal}</dt>
          <dd>{cart.subtotal ? formatMoney(cart.subtotal) : '—'}</dd>
        </div>
      </dl>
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

/**
 * Chỉ để báo trước; phí thật do server tính ở bước thanh toán. Mức miễn phí là con số server dùng để
 * tính (REV-07, U-12), không chép sang web.
 */
function GuestShipping({
  subtotal,
  freeFrom,
}: {
  subtotal: NonNullable<Cart['subtotal']>;
  freeFrom: number;
}) {
  const missing = freeFrom - subtotal.amount;
  const text =
    missing > 0
      ? t.cart.freeShippingMore(formatMoney({ ...subtotal, amount: missing }))
      : t.cart.freeShippingReached;
  return (
    <ShippingProgress
      text={text}
      percent={missing > 0 ? (subtotal.amount / freeFrom) * 100 : 100}
    />
  );
}

function ShippingProgress({ text, percent }: { text: string; percent: number }) {
  return (
    <div className="space-y-2.5">
      <p className="flex items-center gap-2 text-sm font-semibold">
        <Truck aria-hidden className="size-5 shrink-0" strokeWidth={1.75} />
        {text}
      </p>
      <div aria-hidden className="h-1.5 overflow-hidden rounded-full bg-border">
        <div className="h-full rounded-full bg-foreground" style={{ width: `${percent}%` }} />
      </div>
    </div>
  );
}

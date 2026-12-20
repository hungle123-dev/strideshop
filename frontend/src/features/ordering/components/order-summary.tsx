import Image from 'next/image';
import { t } from '@/shared/i18n';
import { formatMoney } from '@/shared/lib/money';
import type { OrderTotals } from '../lib/types';

const s = t.checkout.summary;

/**
 * Tóm tắt bên phải: dòng hàng và tiền do server tính — quote khi đang checkout, đơn đã đặt ở bước
 * nhập thẻ và trang xác nhận.
 */
export function OrderSummary({ quote, isError }: { quote?: OrderTotals; isError: boolean }) {
  return (
    <aside
      className="h-fit space-y-5 border bg-muted p-4 in-data-[area=admin]:bg-card in-data-[area=admin]:shadow-card sm:p-6"
      aria-label={s.title}
    >
      <h2 className="text-lg font-semibold">{s.title}</h2>
      {!quote ? (
        <p className="text-sm text-muted-foreground">{isError ? s.error : s.loading}</p>
      ) : (
        <>
          <ul className="space-y-3">
            {quote.lines.map((line) => (
              <li key={line.skuId} className="flex flex-wrap gap-3 text-sm">
                <div className="relative size-16 shrink-0 overflow-hidden rounded-xl bg-background">
                  {line.imageUrl && (
                    <Image src={line.imageUrl} alt="" fill sizes="64px" className="object-cover" />
                  )}
                </div>
                <div className="min-w-20 flex-1 wrap-anywhere">
                  <p className="font-medium">{line.productName}</p>
                  <p className="text-muted-foreground">
                    {s.lineDetail(line.colorName, line.sizeLabel, line.quantity)}
                  </p>
                </div>
                <p className="ml-auto font-medium">{formatMoney(line.lineTotal)}</p>
              </li>
            ))}
          </ul>
          <dl className="space-y-2 border-t pt-4 text-sm">
            <div className="flex flex-wrap justify-between gap-x-2">
              <dt>{s.subtotal}</dt>
              <dd>{formatMoney(quote.subtotal)}</dd>
            </div>
            {quote.discount.amount > 0 && (
              <div className="flex flex-wrap justify-between gap-x-2 text-sale">
                <dt>{s.discount}</dt>
                <dd>−{formatMoney(quote.discount)}</dd>
              </div>
            )}
            <div className="flex flex-wrap justify-between gap-x-2">
              <dt>{s.shippingFee}</dt>
              <dd>
                {quote.shippingFee.amount === 0
                  ? t.checkout.shipping.free
                  : formatMoney(quote.shippingFee)}
              </dd>
            </div>
            <div className="flex flex-wrap justify-between gap-x-2 border-t pt-2 text-lg font-semibold">
              <dt>{s.total}</dt>
              <dd>{formatMoney(quote.total)}</dd>
            </div>
          </dl>
        </>
      )}
    </aside>
  );
}

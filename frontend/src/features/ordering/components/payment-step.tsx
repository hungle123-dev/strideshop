'use client';

import { Controller, useFormContext, useWatch } from 'react-hook-form';
import { t } from '@/shared/i18n';
import { Label } from '@/shared/ui/label';
import { RadioGroup, RadioGroupItem } from '@/shared/ui/radio-group';
import type { CheckoutValues } from '../lib/checkout-schema';

const p = t.checkout.payment;

/**
 * Bước 3: cách trả tiền + nơi giao. Thẻ được nhập ở bước sau khi đơn đã đặt (WEB-11, DISC-02 B2);
 * thiếu publishable key thì khóa thẻ, không để khách đặt một đơn không trả được.
 */
export function PaymentStep({
  stripeKey,
  onEditAddress,
}: {
  /** Publishable key trang đọc lúc chạy; `null` = chưa cấu hình. */
  stripeKey: string | null;
  onEditAddress: () => void;
}) {
  const { control } = useFormContext<CheckoutValues>();
  const cardReady = stripeKey !== null;
  const [fullName, phone, line1, line2, ward, district, province] = useWatch({
    control,
    name: ['fullName', 'phone', 'line1', 'line2', 'ward', 'district', 'province'],
  });
  const address = [line1, line2, ward, district, province].filter(Boolean).join(', ');

  return (
    <div className="space-y-6">
      <fieldset className="space-y-3">
        <legend className="mb-2 font-medium">{p.title}</legend>
        <Controller
          control={control}
          name="paymentMethod"
          render={({ field }) => (
            <RadioGroup value={field.value} onValueChange={field.onChange}>
              <div className="flex items-start gap-3 rounded-2xl border p-5 transition-colors has-data-[state=checked]:border-foreground has-data-[state=checked]:ring-1 has-data-[state=checked]:ring-foreground">
                <RadioGroupItem id="payment-COD" value="COD" className="mt-0.5" />
                <Label htmlFor="payment-COD" className="flex-col items-start gap-1">
                  <span>{p.COD}</span>
                  <span className="text-xs font-normal text-muted-foreground">{p.codHint}</span>
                </Label>
              </div>
              <div className="flex items-start gap-3 rounded-2xl border p-5 transition-colors has-data-[state=checked]:border-foreground has-data-[state=checked]:ring-1 has-data-[state=checked]:ring-foreground">
                <RadioGroupItem
                  id="payment-CARD"
                  value="CARD"
                  className="mt-0.5"
                  disabled={!cardReady}
                />
                <Label htmlFor="payment-CARD" className="flex-col items-start gap-1">
                  <span>{p.CARD}</span>
                  <span className="text-xs font-normal text-muted-foreground">
                    {cardReady ? p.cardHint : p.cardNotConfigured}
                  </span>
                </Label>
              </div>
            </RadioGroup>
          )}
        />
      </fieldset>
      <section className="rounded-2xl bg-muted p-5 text-sm" aria-label={p.deliverTo}>
        <div className="mb-1 flex justify-between gap-4">
          <h3 className="font-medium">{p.deliverTo}</h3>
          <button type="button" className="underline" onClick={onEditAddress}>
            {t.checkout.edit}
          </button>
        </div>
        <p>
          {fullName} · {phone}
        </p>
        <p className="text-muted-foreground">{address}</p>
      </section>
    </div>
  );
}

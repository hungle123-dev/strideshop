'use client';

import { Controller, useFormContext } from 'react-hook-form';
import { t } from '@/shared/i18n';
import { formatMoney } from '@/shared/lib/money';
import { Label } from '@/shared/ui/label';
import { RadioGroup, RadioGroupItem } from '@/shared/ui/radio-group';
import type { CheckoutValues } from '../lib/checkout-schema';
import type { CheckoutQuote } from '../lib/types';

const s = t.checkout.shipping;

/** Bước 2: phương thức giao hàng; phí lấy từ `/checkout/quote` (M3 chỉ có `STANDARD`). */
export function ShippingStep({ quote }: { quote?: CheckoutQuote }) {
  const { control } = useFormContext<CheckoutValues>();
  const fee = quote?.shippingFee;

  return (
    <fieldset className="space-y-3">
      <legend className="mb-2 font-medium">{s.title}</legend>
      <Controller
        control={control}
        name="shippingMethod"
        render={({ field }) => (
          <RadioGroup value={field.value} onValueChange={field.onChange}>
            <div className="flex items-start gap-3 rounded-2xl border p-5 transition-colors has-data-[state=checked]:border-foreground has-data-[state=checked]:ring-1 has-data-[state=checked]:ring-foreground">
              <RadioGroupItem id="shipping-STANDARD" value="STANDARD" className="mt-0.5" />
              <Label htmlFor="shipping-STANDARD" className="flex-1 flex-col items-start gap-1">
                <span>{s.STANDARD}</span>
                <span className="text-xs font-normal text-muted-foreground">{s.standardHint}</span>
              </Label>
              <span className="text-sm font-medium">
                {fee ? (fee.amount === 0 ? s.free : formatMoney(fee)) : '—'}
              </span>
            </div>
          </RadioGroup>
        )}
      />
    </fieldset>
  );
}

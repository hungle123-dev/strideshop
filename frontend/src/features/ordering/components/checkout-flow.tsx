'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { Check } from 'lucide-react';
import Link from 'next/link';
import { usePathname, useRouter, useSearchParams } from 'next/navigation';
import { useEffect, useRef, useState } from 'react';
import { FormProvider, useForm, useWatch } from 'react-hook-form';
import { useSession } from '@/features/identity';
import { ApiError } from '@/shared/lib/api-client';
import { t } from '@/shared/i18n';
import { formatMoney } from '@/shared/lib/money';
import { routes, withQuery } from '@/shared/lib/routes';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { useCheckoutQuote, usePlaceOrder } from '../hooks/use-checkout';
import {
  checkoutSchema,
  emptyCheckout,
  toPlaceOrderRequest,
  type CheckoutValues,
} from '../lib/checkout-schema';
import {
  CHECKOUT_STEPS,
  LAST_STEP,
  STEP_FIELDS,
  parseStep,
  type CheckoutStep,
} from '../lib/checkout-steps';
import { priceChangeOf } from '../lib/ordering-errors';
import { ContactStep } from './contact-step';
import { OrderSummary } from './order-summary';
import { PaymentStep } from './payment-step';
import { ShippingStep } from './shipping-step';

/**
 * Trang `/checkout` (WEB-10, M3 plan D-11): một form React Hook Form + Zod cho cả 3 bước, bước
 * hiện tại ở `?step=`. Dữ liệu form chỉ sống trong trang: tải lại trang hoặc mở thẳng `?step=3`
 * khi chưa qua bước trước thì quay về bước đầu tiên chưa hoàn thành.
 */
export function CheckoutFlow({ stripeKey }: { stripeKey: string | null }) {
  const router = useRouter();
  const pathname = usePathname();
  const params = useSearchParams();
  const requested = parseStep(params.get('step'));
  // Bước xa nhất đã được phép vào (mọi bước trước đã hợp lệ).
  const [unlocked, setUnlocked] = useState<CheckoutStep>(1);
  const step = Math.min(requested, unlocked) as CheckoutStep;

  const form = useForm<CheckoutValues>({
    resolver: zodResolver(checkoutSchema),
    defaultValues: emptyCheckout,
    mode: 'onTouched',
  });
  // Đang đăng nhập thì điền sẵn email tài khoản (WEB-13). Trang vừa mở chưa biết là ai nên điền sau;
  // khách đã tự gõ email khác thì giữ nguyên.
  const session = useSession();
  const accountEmail = session.status === 'signed-in' ? session.account.email : '';
  const prefilled = useRef('');
  useEffect(() => {
    if (form.getValues('email') !== prefilled.current) return;
    prefilled.current = accountEmail;
    form.resetField('email', { defaultValue: accountEmail });
  }, [accountEmail, form]);

  const shippingMethod = useWatch({ control: form.control, name: 'shippingMethod' });
  const quote = useCheckoutQuote(shippingMethod);
  const placeOrder = usePlaceOrder();

  const goTo = (target: CheckoutStep, replace = false) => {
    const url = withQuery(pathname, target === 1 ? '' : `step=${target}`);
    if (replace) router.replace(url, { scroll: false });
    else router.push(url, { scroll: false });
  };

  useEffect(() => {
    if (requested > unlocked) {
      const url = withQuery(pathname, unlocked === 1 ? '' : `step=${unlocked}`);
      router.replace(url, { scroll: false });
    }
  }, [requested, unlocked, pathname, router]);

  const next = async () => {
    if (!(await form.trigger(STEP_FIELDS[step], { shouldFocus: true }))) return;
    const target = (step + 1) as CheckoutStep;
    setUnlocked((u) => (u < target ? target : u));
    goTo(target);
  };

  // Gửi đúng tổng đang hiện ở tóm tắt (BD-12). Đang tải lại báo giá thì chưa cho bấm: con số khách
  // sắp đồng ý có thể đang đổi.
  const submit = form.handleSubmit((values) => {
    if (!quote.data) return;
    placeOrder.mutate(toPlaceOrderRequest(checkoutSchema.parse(values), quote.data.total));
  });
  const priceChange = priceChangeOf(placeOrder.error);

  if (quote.error instanceof ApiError && quote.error.code === 'CART_EMPTY') {
    return (
      <div className="space-y-4 py-12 text-center">
        <p className="text-lg">{t.checkout.emptyCart}</p>
        <Button asChild>
          <Link href={routes.cart}>{t.checkout.backToCart}</Link>
        </Button>
      </div>
    );
  }

  return (
    <div className="grid gap-8 lg:grid-cols-[1fr_24rem] lg:gap-12">
      <FormProvider {...form}>
        <form
          noValidate
          onSubmit={(e) => {
            e.preventDefault();
            if (step === LAST_STEP) void submit(e);
            else void next();
          }}
          className="space-y-8"
        >
          <ol className="flex gap-2 text-sm" aria-label={t.checkout.progress}>
            {CHECKOUT_STEPS.map((n) => (
              <li
                key={n}
                aria-current={n === step ? 'step' : undefined}
                className={cn(
                  'flex flex-1 items-center gap-2 border-t-2 pt-3 font-medium',
                  n <= step ? 'border-foreground' : 'text-muted-foreground',
                )}
              >
                <span
                  aria-hidden
                  className={cn(
                    'hidden size-6 shrink-0 items-center justify-center rounded-full text-xs sm:flex',
                    n <= step ? 'bg-foreground text-background' : 'bg-muted',
                  )}
                >
                  {n < step ? <Check className="size-3.5" /> : n}
                </span>
                {t.checkout.steps[n]}
              </li>
            ))}
          </ol>
          <h2 className="text-2xl font-semibold">
            <span className="sr-only">{t.checkout.stepOf(step, LAST_STEP)}: </span>
            {t.checkout.steps[step]}
          </h2>

          {step === 1 && <ContactStep />}
          {step === 2 && <ShippingStep quote={quote.data} />}
          {step === 3 && <PaymentStep stripeKey={stripeKey} onEditAddress={() => goTo(1)} />}

          <div className="flex justify-between gap-4">
            {step > 1 ? (
              <Button
                type="button"
                variant="outline"
                size="lg"
                onClick={() => goTo((step - 1) as CheckoutStep)}
              >
                {t.checkout.back}
              </Button>
            ) : (
              <Button asChild variant="outline" size="lg">
                <Link href={routes.cart}>{t.checkout.backToCart}</Link>
              </Button>
            )}
            {step < LAST_STEP ? (
              <Button type="submit" size="lg">
                {t.checkout.next}
              </Button>
            ) : (
              <Button
                type="submit"
                size="lg"
                disabled={placeOrder.isPending || !quote.data || quote.isFetching}
              >
                {placeOrder.isPending ? t.checkout.placing : t.checkout.placeOrder}
              </Button>
            )}
          </div>
          {step === LAST_STEP && priceChange && (
            <p role="alert" className="text-sm font-medium text-sale">
              {t.checkout.priceChanged(
                formatMoney(priceChange.expectedTotal),
                formatMoney(priceChange.total),
              )}
            </p>
          )}
        </form>
      </FormProvider>
      <OrderSummary quote={quote.data} isError={quote.isError} />
    </div>
  );
}

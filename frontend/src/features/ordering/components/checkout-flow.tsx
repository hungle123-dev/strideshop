'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { Check } from 'lucide-react';
import Link from 'next/link';
import { usePathname, useRouter, useSearchParams } from 'next/navigation';
import { useEffect, useRef, useState } from 'react';
import { FormProvider, useForm, useWatch } from 'react-hook-form';
import { authLink, useSession } from '@/features/identity';
import { ApiError } from '@/shared/lib/api-client';
import { t } from '@/shared/i18n';
import { formatMoney } from '@/shared/lib/money';
import { routes, withQuery } from '@/shared/lib/routes';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { useCheckoutQuote, usePlaceOrder } from '../hooks/use-checkout';
import { lastPlacedOrder, readDraft, saveDraft } from '../lib/checkout-draft';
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
import {
  isCartProblem,
  isSummaryOutdated,
  orderingErrorMessage,
  priceChangeOf,
} from '../lib/ordering-errors';
import { ContactStep } from './contact-step';
import { OrderSummary } from './order-summary';
import { PaymentStep } from './payment-step';

/**
 * Trang `/checkout` (WEB-10, M3 plan D-11, REV-07): một form React Hook Form + Zod cho cả 2 bước,
 * bước hiện tại ở `?step=`. Bản nháp nằm trong `sessionStorage` của tab (Q-3): tải lại trang thì về
 * đúng bước với các ô đã gõ; mở thẳng `?step=2` khi chưa qua bước 1 thì quay về bước 1.
 */
export function CheckoutFlow({ stripeKey }: { stripeKey: string | null }) {
  const router = useRouter();
  const pathname = usePathname();
  const params = useSearchParams();
  const requested = parseStep(params.get('step'));
  // Bước xa nhất đã được phép vào (mọi bước trước đã hợp lệ). Bản nháp chỉ đọc được sau khi trang
  // đã chạy ở trình duyệt, nên lúc đầu là 1 rồi mới khôi phục.
  const [unlocked, setUnlocked] = useState<CheckoutStep>(1);
  const [restored, setRestored] = useState(false);
  const step = Math.min(requested, unlocked) as CheckoutStep;

  const form = useForm<CheckoutValues>({
    resolver: zodResolver(checkoutSchema),
    defaultValues: emptyCheckout,
    mode: 'onTouched',
  });

  // Khôi phục bản nháp một lần (U-4). `sessionStorage` chỉ có ở trình duyệt, sau khi trang đã khớp
  // với HTML của server: đọc sớm hơn thì hai bên vẽ khác nhau. Như `password-reset-forms`, đây là
  // đồng bộ một lần từ hệ thống ngoài React, nên đặt state ngay trong effect là chủ ý.
  useEffect(() => {
    const draft = readDraft();
    if (draft) {
      form.reset({ ...emptyCheckout, ...draft.values });
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setUnlocked(parseStep(String(draft.unlocked)));
    }
    setRestored(true);
  }, [form]);

  // Mỗi lần gõ thì lưu lại, kèm bước đã vào được.
  const values = useWatch({ control: form.control });
  useEffect(() => {
    if (restored) saveDraft({ values: { ...emptyCheckout, ...values }, unlocked });
  }, [values, unlocked, restored]);

  // Đang đăng nhập thì điền sẵn email tài khoản (WEB-13). Trang vừa mở chưa biết là ai nên điền sau;
  // khách đã tự gõ email khác (hoặc bản nháp có email) thì giữ nguyên.
  const session = useSession();
  const accountEmail = session.status === 'signed-in' ? session.account.email : '';
  const prefilled = useRef('');
  useEffect(() => {
    if (!restored || form.getValues('email') !== prefilled.current) return;
    prefilled.current = accountEmail;
    form.setValue('email', accountEmail);
  }, [accountEmail, form, restored]);

  const shippingMethod = useWatch({ control: form.control, name: 'shippingMethod' });
  const paymentMethod = useWatch({ control: form.control, name: 'paymentMethod' });
  const quote = useCheckoutQuote(shippingMethod);
  const placeOrder = usePlaceOrder();

  const goTo = (target: CheckoutStep, replace = false) => {
    const url = withQuery(pathname, target === 1 ? '' : `step=${target}`);
    if (replace) router.replace(url, { scroll: false });
    else router.push(url, { scroll: false });
  };

  useEffect(() => {
    if (restored && requested > unlocked) {
      const url = withQuery(pathname, unlocked === 1 ? '' : `step=${unlocked}`);
      router.replace(url, { scroll: false });
    }
  }, [requested, unlocked, pathname, router, restored]);

  const next = async () => {
    if (!(await form.trigger(STEP_FIELDS[step], { shouldFocus: true }))) return;
    const target = (step + 1) as CheckoutStep;
    setUnlocked((u) => (u < target ? target : u));
    goTo(target);
  };

  // Gửi đúng tổng và đúng giỏ đang hiện ở tóm tắt (BD-12, REV-07 U-1). Đang tải lại báo giá thì chưa
  // cho bấm: thứ khách sắp đồng ý có thể đang đổi.
  const submit = form.handleSubmit((checked) => {
    if (!quote.data) return;
    placeOrder.mutate(toPlaceOrderRequest(checkoutSchema.parse(checked), quote.data));
  });
  const priceChange = priceChangeOf(placeOrder.error);
  const cartChanged =
    placeOrder.error instanceof ApiError && placeOrder.error.code === 'CART_CHANGED';

  if (quote.error instanceof ApiError && quote.error.code === 'CART_EMPTY') {
    // Thường là vừa đặt xong rồi bấm Back (U-2): hàng đã rời giỏ cùng lúc với đơn.
    const placed = lastPlacedOrder();
    return (
      <div className="space-y-4 py-12 text-center">
        <p className="text-lg">{placed ? t.checkout.justPlaced(placed) : t.checkout.emptyCart}</p>
        <div className="flex flex-wrap justify-center gap-3">
          {placed && (
            <Button asChild>
              <Link href={routes.orderConfirmation(placed)}>{t.checkout.viewPlacedOrder}</Link>
            </Button>
          )}
          <Button asChild variant={placed ? 'outline' : 'default'}>
            <Link href={routes.cart}>{t.checkout.backToCart}</Link>
          </Button>
        </div>
      </div>
    );
  }

  if (isCartProblem(quote.error)) {
    // REV-08: thiếu hàng hay ngừng bán thì nói ngay ở bước đầu, không đợi tới lúc bấm Đặt hàng.
    return (
      <div className="space-y-4 py-12 text-center" role="alert">
        <p className="text-lg">{orderingErrorMessage(quote.error)}</p>
        <Button asChild>
          <Link href={routes.cart}>{t.checkout.backToCart}</Link>
        </Button>
      </div>
    );
  }

  return (
    <div className="grid gap-8 lg:grid-cols-[minmax(0,1.5fr)_minmax(20rem,1fr)] lg:gap-12">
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
          <h2 className="section-title">
            <span className="sr-only">{t.checkout.stepOf(step, LAST_STEP)}: </span>
            {t.checkout.steps[step]}
          </h2>

          {step === 1 && session.status === 'guest' && (
            // U-9: thành viên được miễn phí giao hàng; đăng nhập xong quay lại đúng đây
            <p className="rounded-2xl bg-muted p-4 text-sm">
              {t.checkout.memberPerk}{' '}
              <Link
                href={authLink(routes.login, routes.checkout)}
                className="font-medium underline underline-offset-4"
              >
                {t.checkout.signInForFreeShipping}
              </Link>
            </p>
          )}
          {step === 1 && <ContactStep />}
          {step === 2 && <PaymentStep stripeKey={stripeKey} onEditAddress={() => goTo(1)} />}

          <div className="flex flex-col-reverse gap-3 [&_button]:w-full">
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
                {placeOrder.isPending
                  ? t.checkout.placing
                  : paymentMethod === 'CARD'
                    ? t.checkout.continueToCard
                    : t.checkout.placeOrder}
              </Button>
            )}
          </div>
          {step === LAST_STEP && isSummaryOutdated(placeOrder.error) && (
            <p role="alert" className="text-sm font-medium text-sale">
              {cartChanged
                ? t.checkout.cartChanged
                : priceChange &&
                  t.checkout.priceChanged(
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

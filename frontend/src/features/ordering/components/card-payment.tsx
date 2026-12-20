'use client';

import { Elements, PaymentElement, useElements, useStripe } from '@stripe/react-stripe-js';
import { useRouter } from 'next/navigation';
import { useEffect, useState, type FormEvent } from 'react';
import { ApiError } from '@/shared/lib/api-client';
import { t } from '@/shared/i18n';
import { formatMoney } from '@/shared/lib/money';
import { routes } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { useCancelUnpaidOrder, useCardPayment, useOrderDetail } from '../hooks/use-checkout';
import { payBeforeOf } from '../lib/checkout-draft';
import { getStripe } from '../lib/stripe';
import type { OrderDetail } from '../lib/types';
import { OrderSummary } from './order-summary';

const c = t.cardPayment;

/** Đơn không còn nhận thẻ (đã trả, đã hết hạn, vừa bị thay): trang xác nhận nói đúng trạng thái. */
const ENDED = ['ORDER_NOT_PAYABLE', 'PAYMENT_CLOSED'];

/**
 * Bước 4: nhập thẻ cho đơn đã đặt (WEB-11, DISC-02 B2). Trang riêng theo mã đơn chứ không là state
 * của `/checkout`: đơn đã nằm trên server, tải lại trang hay quay lại từ trang xác nhận vẫn trả
 * tiếp được (đang đăng nhập, hoặc cookie `order_access` trong 1 giờ).
 *
 * `clientSecret` lấy từ `POST /checkout/orders/{n}/payment`: cổng lỗi (503) thì cho thử lại; đơn
 * không còn chờ trả thì sang trang xác nhận.
 */
export function CardPayment({
  orderNumber,
  stripeKey,
}: {
  orderNumber: string;
  /** Publishable key trang đọc lúc chạy; `null` = chưa cấu hình. */
  stripeKey: string | null;
}) {
  const router = useRouter();
  const configured = stripeKey !== null;
  const order = useOrderDetail(orderNumber);
  const payment = useCardPayment(orderNumber, configured);

  const unavailable = !configured || payment.data?.provider === 'FAKE';
  const ended =
    (order.data !== undefined && order.data.status !== 'PENDING_PAYMENT') ||
    (payment.error instanceof ApiError && ENDED.includes(payment.error.code));

  useEffect(() => {
    if (ended) router.replace(routes.orderConfirmation(orderNumber));
  }, [ended, orderNumber, router]);

  return (
    <div className="grid gap-8 lg:grid-cols-[minmax(0,1.5fr)_minmax(20rem,1fr)] lg:gap-12">
      <section className="space-y-6" aria-labelledby="card-payment-title">
        <div className="space-y-2">
          <h2 id="card-payment-title" className="text-lg font-semibold">
            {unavailable ? c.unavailable : payment.data ? c.title : c.paymentTitle}
          </h2>
          <p className="text-sm text-muted-foreground">
            {unavailable || !payment.data ? c.heldOrder(orderNumber) : c.intro(orderNumber)}
          </p>
          {!ended && <PayCountdown orderNumber={orderNumber} />}
        </div>
        {ended ? null : unavailable ? (
          <Notice text={c.notConfigured} />
        ) : payment.data ? (
          <Elements
            // Payment Element không đổi được clientSecret sau khi tạo: lần thử mới → dựng lại.
            key={payment.data.clientSecret}
            stripe={getStripe(stripeKey)}
            options={{ clientSecret: payment.data.clientSecret, locale: 'vi' }}
          >
            <CardForm orderNumber={orderNumber} order={order.data} />
          </Elements>
        ) : payment.error instanceof ApiError && payment.error.code === 'ORDER_NOT_FOUND' ? (
          <Notice text={c.notFound} />
        ) : payment.isError ? (
          <div className="space-y-3" role="alert">
            <p>{c.providerUnavailable}</p>
            <Button variant="outline" onClick={() => void payment.refetch()}>
              {c.retry}
            </Button>
          </div>
        ) : (
          <p className="text-muted-foreground">{c.loading}</p>
        )}
        {/* chỉ khi đọc được đơn: không có quyền xem thì cũng không bỏ được */}
        {!ended && order.data && (
          <UnpaidOrderActions primary={unavailable} orderNumber={orderNumber} />
        )}
      </section>
      <OrderSummary quote={order.data} isError={order.isError} />
    </div>
  );
}

/**
 * Còn bao lâu để trả (REV-08): đơn thẻ giữ hàng 15 phút, hết giờ thì job hủy đơn. Chỉ biết hạn khi
 * tab này vừa đặt đơn (lưu lúc đặt); mở từ nơi khác thì không hiện, câu giới thiệu vẫn nói 15 phút.
 * Hết giờ không tự chuyển trang: trang xác nhận đơn chỉ đổi khi job đã hủy đơn thật.
 */
function PayCountdown({ orderNumber }: { orderNumber: string }) {
  const [deadline, setDeadline] = useState<Date | null>(null);
  const [now, setNow] = useState(() => Date.now());
  // `sessionStorage` chỉ đọc được sau khi trang đã khớp HTML của server (như bản nháp checkout):
  // đồng bộ một lần từ ngoài React, nên đặt state trong effect là chủ ý.
  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setDeadline(payBeforeOf(orderNumber));
  }, [orderNumber]);
  useEffect(() => {
    if (!deadline) return;
    const timer = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, [deadline]);
  if (!deadline) return null;
  const left = Math.max(0, Math.floor((deadline.getTime() - now) / 1000));
  const time = `${Math.floor(left / 60)}:${String(left % 60).padStart(2, '0')}`;
  return (
    <p className="text-sm font-medium" role="timer" aria-live="off">
      {left > 0 ? c.timeLeft(time) : c.timeUp}
    </p>
  );
}

function Notice({ text }: { text: string }) {
  return <p role="alert">{text}</p>;
}

/**
 * Đơn đã đặt nhưng chưa trả (REV-07, U-7): khách đổi ý về cách trả, hoặc thôi mua. Cả hai đều bỏ
 * đơn này; hàng về lại giỏ ngay (B-7). "Đổi cách thanh toán" mở checkout để đặt lại với cách khác.
 */
export function UnpaidOrderActions({
  orderNumber,
  primary = false,
}: {
  orderNumber: string;
  primary?: boolean;
}) {
  const change = useCancelUnpaidOrder(orderNumber, 'checkout');
  const abandon = useCancelUnpaidOrder(orderNumber, 'order');
  const busy = change.isPending || abandon.isPending;
  return (
    <div className="space-y-2 border-t pt-6">
      <div className="flex flex-wrap gap-3">
        <Button
          variant={primary ? 'default' : 'outline'}
          disabled={busy}
          onClick={() => change.mutate()}
        >
          {change.isPending ? c.abandoning : c.changeMethod}
        </Button>
        <Button variant="ghost" disabled={busy} onClick={() => abandon.mutate()}>
          {abandon.isPending ? c.abandoning : c.abandon}
        </Button>
      </div>
      <p className="text-sm text-muted-foreground">{c.changeMethodHint}</p>
    </div>
  );
}

/**
 * Form trong `<Elements>`. `redirect: 'if_required'`: thẻ không cần 3-D Secure trả xong ngay tại
 * trang, thẻ cần thì Stripe chuyển sang ngân hàng rồi về `return_url` (trang xác nhận). Cả hai
 * đường đều tới trang xác nhận, nơi chờ webhook đổi đơn sang `PAID` — client không tự kết luận đơn
 * đã trả.
 *
 * Thẻ bị từ chối: ở lại trang, thử tiếp trên cùng PaymentIntent tới khi hết 15 phút (BD-14).
 */
function CardForm({ orderNumber, order }: { orderNumber: string; order?: OrderDetail }) {
  const stripe = useStripe();
  const elements = useElements();
  const router = useRouter();
  const [paying, setPaying] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const confirmation = routes.orderConfirmation(orderNumber);

  const pay = async (event: FormEvent) => {
    event.preventDefault();
    if (!stripe || !elements || paying) return;
    setPaying(true);
    setMessage(null);
    try {
      const result = await stripe.confirmPayment({
        elements,
        confirmParams: { return_url: new URL(confirmation, window.location.origin).toString() },
        redirect: 'if_required',
      });
      if (result.error) {
        // PaymentIntent đã bị hủy (hết 15 phút) hoặc đã trả ở tab khác: trang xác nhận nói rõ.
        if (result.error.code === 'payment_intent_unexpected_state') {
          router.push(confirmation);
          return;
        }
        // Lỗi thẻ và lỗi nhập liệu có câu tiếng Việt của Stripe (locale 'vi'); còn lại là lỗi chung.
        const shown =
          result.error.type === 'card_error' || result.error.type === 'validation_error';
        setMessage(shown && result.error.message ? result.error.message : c.generic);
        setPaying(false);
        return;
      }
      if (result.paymentIntent.status === 'requires_payment_method') {
        setMessage(c.declined);
        setPaying(false);
        return;
      }
      // succeeded / processing: webhook sẽ đổi trạng thái đơn.
      router.push(confirmation);
    } catch {
      setMessage(c.generic);
      setPaying(false);
    }
  };

  return (
    <form onSubmit={(e) => void pay(e)} className="space-y-6" noValidate>
      <PaymentElement />
      {message && (
        <p role="alert" className="text-sm text-destructive">
          {message}
        </p>
      )}
      <Button type="submit" size="lg" className="w-full" disabled={!stripe || !elements || paying}>
        {paying ? c.paying : order ? c.payAmount(formatMoney(order.total)) : c.pay}
      </Button>
    </form>
  );
}

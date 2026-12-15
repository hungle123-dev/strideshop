import { createHmac, randomUUID } from 'node:crypto';
import { expect, request, type APIRequestContext } from '@playwright/test';
import { BACKEND_URL, WEBHOOK_SECRET } from '../scripts/stack.mjs';
import { withDb } from './db.ts';

/**
 * Thay Stripe trong E2E (M4 plan D-11). CI không có tài khoản Stripe nên backend chạy cổng giả và
 * web không hiện ô nhập thẻ. Helper làm hai việc Stripe vẫn làm:
 *
 * 1. Mở lần thử thanh toán như trang nhập thẻ (`POST /checkout/orders/{n}/payment`), lấy mã
 *    PaymentIntent giả.
 * 2. Gửi webhook về kết quả, ký đúng cách Stripe ký: `v1` = HMAC-SHA256 của `"<t>.<body>"`.
 *
 * Phần còn lại (đổi trạng thái đơn, trừ kho, hoàn tiền) là code thật của backend.
 */

/**
 * Mở lần thử thanh toán cho đơn, trả mã PaymentIntent. `api` phải có quyền xem đơn: cookie
 * `order_access` của khách vãng lai (`page.request`), hoặc access token của tài khoản ({@link
 * signedInApi}).
 */
export async function openPayment(api: APIRequestContext, orderNumber: string): Promise<string> {
  const response = await api.post(`/api/v1/checkout/orders/${orderNumber}/payment`);
  expect(response.status(), await response.text()).toBe(200);
  expect((await response.json()).data.provider).toBe('FAKE');
  return withDb(async (db) => {
    const { rows } = await db.query<{ provider_ref: string }>(
      `SELECT a.provider_ref FROM payment.payment_attempt a
       JOIN payment.payment p ON p.id = a.payment_id
       WHERE p.order_number = $1 ORDER BY a.position DESC LIMIT 1`,
      [orderNumber],
    );
    if (rows.length !== 1) throw new Error(`No payment attempt for ${orderNumber}`);
    return rows[0].provider_ref;
  });
}

/**
 * Gọi API bằng tài khoản như trình duyệt đã đăng nhập, nhưng ở phiên riêng: đăng nhập lần nữa
 * không đụng tới cookie của trang đang test.
 */
export async function signedInApi(email: string, password: string): Promise<APIRequestContext> {
  const login = await request.newContext({ baseURL: BACKEND_URL });
  const response = await login.post('/api/v1/auth/login', { data: { email, password } });
  expect(response.status(), await response.text()).toBe(200);
  const token: string = (await response.json()).data.accessToken;
  await login.dispose();
  return request.newContext({
    baseURL: BACKEND_URL,
    extraHTTPHeaders: { Authorization: `Bearer ${token}` },
  });
}

/** Stripe báo đã thu được tiền. */
export const paymentSucceeded = (paymentIntent: string) =>
  sendWebhook('payment_intent.succeeded', paymentIntent, null);

/** Stripe báo thẻ bị từ chối (`card_declined`): PaymentIntent vẫn mở, khách thử lại được. */
export const paymentFailed = (paymentIntent: string) =>
  sendWebhook('payment_intent.payment_failed', paymentIntent, 'card_declined');

async function sendWebhook(type: string, paymentIntent: string, failureCode: string | null) {
  const body = JSON.stringify({
    id: `evt_e2e_${randomUUID().replaceAll('-', '')}`,
    object: 'event',
    created: Math.floor(Date.now() / 1000),
    livemode: false,
    type,
    data: {
      object: {
        id: paymentIntent,
        object: 'payment_intent',
        status: failureCode ? 'requires_payment_method' : 'succeeded',
        last_payment_error: failureCode ? { type: 'card_error', code: failureCode } : null,
      },
    },
  });
  const timestamp = Math.floor(Date.now() / 1000);
  const v1 = createHmac('sha256', WEBHOOK_SECRET).update(`${timestamp}.${body}`).digest('hex');

  const api = await request.newContext({ baseURL: BACKEND_URL });
  try {
    const response = await api.post('/api/v1/webhooks/stripe', {
      headers: {
        'Content-Type': 'application/json',
        'Stripe-Signature': `t=${timestamp},v1=${v1}`,
      },
      data: body,
    });
    expect(response.status(), await response.text()).toBe(200);
  } finally {
    await api.dispose();
  }
}

/** Trạng thái đơn trong DB, để kiểm điều trang web không nói ra. */
export function orderStatusOf(orderNumber: string): Promise<string> {
  return withDb(async (db) => {
    const { rows } = await db.query<{ status: string }>(
      'SELECT status FROM ordering.orders WHERE order_number = $1',
      [orderNumber],
    );
    if (rows.length !== 1) throw new Error(`No order ${orderNumber}`);
    return rows[0].status;
  });
}

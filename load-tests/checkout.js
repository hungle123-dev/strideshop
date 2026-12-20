// NFR-PERF-02: đặt đơn, p95 < 800 ms ở 20 đơn/giây, nửa khách vãng lai nửa thành viên (PERF-04).
// GHI DỮ LIỆU THẬT vào DB: tài khoản, đơn, tồn kho. Backup trước, khôi phục sau: docs/perf/staging-k6.md.
import http from 'k6/http';
import { check, fail } from 'k6';
import exec from 'k6/execution';

const API = `${__ENV.BASE_URL}/api/v1`;
const RPS = Number(__ENV.RPS || 20);
const SECONDS = Number(__ENV.SECONDS || 60);
const WARMUP = 15;
// Mỗi thành viên đặt lại sau MEMBERS / (RPS / 2) giây: đủ lâu để đơn trước xong hẳn, vì hai đơn cùng
// lúc của một người dùng chung một giỏ.
const MEMBERS = Number(__ENV.MEMBERS || RPS * 5);

const load = (startTime, duration) => ({
  executor: 'constant-arrival-rate',
  rate: RPS,
  timeUnit: '1s',
  startTime: `${startTime}s`,
  duration: `${duration}s`,
  preAllocatedVUs: 200,
  maxVUs: 300,
  gracefulStop: '30s',
});

export const options = {
  setupTimeout: '5m',
  scenarios: { warmup: load(0, WARMUP), measured: load(WARMUP + 5, SECONDS) },
  thresholds: {
    'http_req_duration{scenario:measured,name:order}': ['p(95)<800'],
    // hai dòng dưới để báo riêng từng loại khách
    'http_req_duration{scenario:measured,name:order,buyer:guest}': ['p(95)<800'],
    'http_req_duration{scenario:measured,name:order,buyer:member}': ['p(95)<800'],
    'http_req_failed{scenario:measured}': ['rate==0'],
    checks: ['rate==1'],
    'dropped_iterations{scenario:measured}': ['count==0'],
  },
  summaryTrendStats: ['med', 'p(95)', 'p(99)', 'max'],
};

const json = (extra = {}) => ({ 'Content-Type': 'application/json', ...extra });

// Không tính giờ: BCrypt cố ý chậm, đăng ký trong lúc đo sẽ làm sai số (perf/checkout.md §4)
export function setup() {
  const run = Date.now();
  const password = `${crypto.randomUUID()}`;
  const tokens = [];
  for (let i = 0; i < MEMBERS; i++) {
    const body = JSON.stringify({ email: `load-${run}-${i}@example.com`, password });
    const made = http.post(`${API}/auth/register`, body, { headers: json() });
    const signedIn = http.post(`${API}/auth/login`, body, { headers: json() });
    if (made.status !== 201 || signedIn.status !== 200) fail(`member ${i}: ${made.status}, ${signedIn.status}`);
    tokens.push(signedIn.json('data.accessToken'));
  }

  // Mỗi đơn một SKU khác nhau: nhiều SKU chỉ còn 1 chiếc, mua lần hai là hết hàng
  const needed = RPS * (WARMUP + SECONDS);
  const skus = [];
  for (let page = 1; page <= 20 && skus.length < needed; page++) {
    for (const card of http.get(`${API}/products?page=${page}&pageSize=48`).json('content')) {
      const sizes = http.get(`${API}/products/${card.colorwayCode}`).json('data.colorway.sizes');
      sizes.filter((s) => s.availability === 'IN_STOCK' || s.availability === 'LOW').forEach((s) => skus.push(s.skuId));
    }
  }
  if (skus.length < needed) fail(`need ${needed} SKUs in stock, found ${skus.length}`);
  return { tokens, skus, run };
}

export default function ({ tokens, skus, run }) {
  const i = exec.scenario.iterationInTest;
  const member = i % 2 === 1;
  const turn = Math.floor(i / 2);
  const buyer = member ? 'member' : 'guest';
  const auth = member ? { Authorization: `Bearer ${tokens[turn % tokens.length]}` } : {};
  const call = (name, path, body, headers, cookies) =>
    http.post(`${API}${path}`, JSON.stringify(body), {
      headers: json({ ...auth, ...headers }),
      cookies,
      tags: { name, buyer },
    });

  const offset = exec.scenario.name === 'warmup' ? RPS * SECONDS : 0;
  const added = call('cart', '/cart/items', { skuId: skus[(i + offset) % skus.length], quantity: 1 });
  if (!check(added, { 'added to cart': (r) => r.status === 200 })) return;
  // gửi tay: cookie có Secure, k6 không tự gửi nó qua http khi chạy thử ở máy dev
  const cookies = member ? {} : { cart_id: { value: added.cookies.cart_id[0].value, replace: true } };

  const quote = call('quote', '/checkout/quote', { shippingMethod: 'STANDARD' }, {}, cookies);
  if (!check(quote, { 'got a quote': (r) => r.status === 200 })) return;

  const placed = call(
    'order',
    '/checkout/orders',
    {
      email: `load-${run}@example.com`,
      shippingAddress: {
        fullName: 'Load Test',
        phone: '0901234567',
        line1: '1 Test',
        ward: 'Phuong 1',
        province: 'Ha Noi',
      },
      shippingMethod: 'STANDARD',
      paymentMethod: turn % 2 ? 'CARD' : 'COD', // đặt đơn thẻ chưa gọi Stripe; chỉ bước trả tiền mới gọi
      expectedTotal: quote.json('data.total'),
      // REV-07: the cart the buyer was quoted
      expectedCartVersion: quote.json('data.cartVersion'),
    },
    { 'Idempotency-Key': crypto.randomUUID() },
    cookies,
  );
  if (!check(placed, { 'order placed': (r) => r.status === 201 })) {
    console.error(`${buyer} order ${placed.status} ${String(placed.body).slice(0, 200)}`);
  }
}

// Đo sơ bộ POST /api/v1/checkout/orders (REL-04, NFR-PERF-02). Cách chạy: docs/perf/checkout.md.
// Nhịp gửi cố định (không chờ request trước xong), như constant-arrival-rate của k6: server chậm
// thì hàng đợi dài ra và lộ trong số đo, thay vì tự giảm tải.
//
//   node docs/perf/checkout.mjs <baseUrl> <rps> <giây> < skus.txt
//
// Mỗi lượt là một khách mới: thêm 1 SKU vào giỏ và xem tổng tiền (không tính giờ) rồi đặt đơn
// (tính giờ), xen kẽ COD và thẻ. 10 giây đầu là làm nóng, không tính. Từ ORD-11 (REL-05) đặt đơn
// phải gửi lại tổng tiền đã thấy (`expectedTotal`), nên có thêm bước xem tổng tiền.
import { randomUUID } from 'node:crypto';
import { readFileSync } from 'node:fs';

const [baseUrl, rps, seconds] = [process.argv[2], Number(process.argv[3]), Number(process.argv[4])];
const skus = readFileSync(0, 'utf8').split(/\s+/).filter(Boolean);
if (!baseUrl || !rps || !seconds || !skus.length) {
  throw new Error('usage: node checkout.mjs <baseUrl> <rps> <seconds> < skus.txt (danh sách SKU không được rỗng)');
}
const WARMUP_S = 10;
const samples = { COD: [], CARD: [] };
const failures = new Map();

const post = (path, body, headers = {}) =>
  fetch(`${baseUrl}/api/v1${path}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...headers },
    body: JSON.stringify(body),
  });

async function buyer(i, measured) {
  const fail = (what) => failures.set(what, (failures.get(what) ?? 0) + 1);
  try {
    const added = await post('/cart/items', { skuId: skus[i % skus.length], quantity: 1 });
    const cookie = added.headers.getSetCookie().find((c) => c.startsWith('cart_id='))?.split(';')[0];
    await added.arrayBuffer();
    if (!added.ok || !cookie) return fail(`cart ${added.status}`);

    const quoted = await post('/checkout/quote', { shippingMethod: 'STANDARD' }, { Cookie: cookie });
    if (!quoted.ok) return fail(`quote ${quoted.status}`);
    const expectedTotal = (await quoted.json()).data.total;

    const paymentMethod = i % 2 ? 'CARD' : 'COD';
    const started = performance.now();
    const placed = await post(
      '/checkout/orders',
      {
        email: `load${i}@example.com`,
        shippingAddress: { fullName: 'Load Test', phone: '0901234567', line1: '1 Test', line2: '', ward: '', district: '', province: 'Ha Noi' },
        shippingMethod: 'STANDARD',
        paymentMethod,
        expectedTotal,
      },
      { Cookie: cookie, 'Idempotency-Key': randomUUID() },
    );
    const text = await placed.text();
    const elapsed = performance.now() - started;
    if (placed.status !== 201) return fail(`order ${placed.status} ${text.slice(0, 160)}`);
    if (measured) samples[paymentMethod].push(elapsed);
  } catch (error) {
    fail(String(error.cause ?? error));
  }
}

const total = (WARMUP_S + seconds) * rps;
const begin = performance.now();
const running = [];
for (let i = 0; i < total; i++) {
  const wait = begin + (i * 1000) / rps - performance.now();
  if (wait > 0) await new Promise((resolve) => setTimeout(resolve, wait));
  running.push(buyer(i, i >= WARMUP_S * rps));
}
await Promise.all(running);

const report = (name, values) => {
  if (!values.length) return console.log(`${name.padEnd(5)} n=0`);
  const sorted = values.toSorted((a, b) => a - b);
  const at = (p) => sorted[Math.max(0, Math.ceil(p * sorted.length) - 1)].toFixed(1);
  console.log(`${name.padEnd(5)} n=${sorted.length} p50=${at(0.5)} p95=${at(0.95)} p99=${at(0.99)} max=${at(1)} ms`);
};
report('COD', samples.COD);
report('CARD', samples.CARD);
report('ALL', [...samples.COD, ...samples.CARD]);
console.log('failures:', failures.size ? Object.fromEntries(failures) : 0);

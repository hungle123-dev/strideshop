// NFR-PERF-01: danh sách và chi tiết sản phẩm, p95 < 300 ms ở 100 request/giây (PERF-04).
// Chỉ đọc, không ghi gì vào DB. Cách chạy và kết quả: docs/perf/staging-k6.md.
import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';

const API = `${__ENV.BASE_URL}/api/v1`;
const RPS = Number(__ENV.RPS || 100);
const SECONDS = Number(__ENV.SECONDS || 60);
const WARMUP = 15;

// Nhịp gửi cố định: server chậm thì request dồn lại và lộ trong số đo, thay vì k6 tự giảm tải.
const load = (fn, startTime, duration) => ({
  executor: 'constant-arrival-rate',
  exec: fn,
  rate: RPS,
  timeUnit: '1s',
  startTime: `${startTime}s`,
  duration: `${duration}s`,
  preAllocatedVUs: 200,
  maxVUs: 300,
  gracefulStop: '10s',
});

export const options = {
  scenarios: {
    warmup: load('mixed', 0, WARMUP),
    list: load('list', WARMUP + 5, SECONDS),
    detail: load('detail', WARMUP + 5 + SECONDS + 5, SECONDS),
  },
  // mỗi tiêu chí chỉ tính lượt đo của nó, không tính làm nóng
  thresholds: {
    'http_req_duration{scenario:list}': ['p(95)<300'],
    'http_req_duration{scenario:detail}': ['p(95)<300'],
    'http_req_failed{scenario:list}': ['rate==0'],
    'http_req_failed{scenario:detail}': ['rate==0'],
    'dropped_iterations{scenario:list}': ['count==0'],
    'dropped_iterations{scenario:detail}': ['count==0'],
  },
  summaryTrendStats: ['med', 'p(95)', 'p(99)', 'max'],
};

// Các kiểu xem danh sách khách hay dùng; trang khác nhau để không hỏi mãi một câu
const FILTERS = ['', 'gender=MEN', 'gender=WOMEN', 'sort=price_asc', 'onSale=true', 'gender=MEN&sort=price_desc'];

export function setup() {
  const codes = [];
  for (let page = 1; page <= 10; page++) {
    const res = http.get(`${API}/products?page=${page}&pageSize=48`);
    if (res.status !== 200) exec.test.abort(`GET /products -> ${res.status}`);
    res.json('content').forEach((card) => codes.push(card.colorwayCode));
  }
  return { codes };
}

export function list() {
  const i = exec.scenario.iterationInTest;
  const page = 1 + (Math.floor(i / FILTERS.length) % 5);
  const res = http.get(`${API}/products?${FILTERS[i % FILTERS.length]}&page=${page}&pageSize=24`, {
    tags: { name: 'GET /products' },
  });
  check(res, { 'list: 200, has products': (r) => r.status === 200 && r.json('content').length > 0 });
}

export function detail({ codes }) {
  const code = codes[exec.scenario.iterationInTest % codes.length];
  const res = http.get(`${API}/products/${code}`, { tags: { name: 'GET /products/{code}' } });
  check(res, { 'detail: 200, right product': (r) => r.status === 200 && r.json('data.colorway.code') === code });
}

export function mixed(data) {
  if (exec.scenario.iterationInTest % 2) list();
  else detail(data);
}

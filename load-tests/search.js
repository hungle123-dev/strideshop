import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';
import { Trend } from 'k6/metrics';

// WEB-17 tải song song danh sách và facet. 50 cặp/giây = 100 request/giây.
const api = `${__ENV.BASE_URL}/api/v1`;
const pairTime = new Trend('listing_with_facets', true);
const run = (fn, rate, startTime) => ({
  executor: 'constant-arrival-rate', exec: fn, rate, timeUnit: '1s', duration: '60s',
  startTime, preAllocatedVUs: 100, maxVUs: 200, gracefulStop: '5s',
});

export const options = {
  scenarios: {
    listing: run('listing', 50, '0s'),
    suggest: run('suggest', 100, '65s'),
  },
  thresholds: {
    listing_with_facets: ['p(95)<300'],
    'http_req_duration{scenario:suggest}': ['p(95)<200'],
    checks: ['rate==1'],
    http_req_failed: ['rate==0'],
    dropped_iterations: ['count==0'],
  },
  summaryTrendStats: ['med', 'p(95)', 'p(99)', 'max'],
};

export function listing() {
  const filter = ['q=giay+chay+bo', 'gender=MEN', 'gender=WOMEN', 'onSale=true'][exec.scenario.iterationInTest % 4];
  const start = Date.now();
  const [page, counts] = http.batch([
    ['GET', `${api}/products?${filter}&page=1&pageSize=24`],
    ['GET', `${api}/products/facets?${filter}`],
  ]);
  pairTime.add(Date.now() - start);
  check(page, { 'listing has results': (r) => r.status === 200 && r.json('content').length > 0 });
  check(counts, { 'facets include colors': (r) => r.status === 200 && Object.keys(r.json('data.color')).length > 0 });
}

export function suggest() {
  const q = ['giay', 'giay+ch', 'giay+chay', 'den'][exec.scenario.iterationInTest % 4];
  const res = http.get(`${api}/search/suggestions?q=${q}`);
  check(res, { 'suggestions: 1 to 8': (r) => r.status === 200 && r.json('data').length > 0 && r.json('data').length <= 8 });
}

// Build rồi chạy bản production của frontend. Build lại mỗi lần vì địa chỉ backend của rewrite
// /api/v1/* được ghi cứng lúc build.
import { existsSync } from 'node:fs';
import { cp } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { run } from './run.mjs';
import { BACKEND_URL, FRONTEND_PORT, FRONTEND_URL } from './stack.mjs';

const cwd = fileURLToPath(new URL('../../frontend', import.meta.url));
const env = {
  ...process.env,
  API_INTERNAL_URL: BACKEND_URL,
  SITE_URL: FRONTEND_URL,
  // Biến môi trường thắng .env.local: key Stripe của máy dev không lọt vào bản build này. Key giả
  // để web cho chọn "Thẻ"; backend chạy cổng giả nên trang nhập thẻ không dựng form Stripe, test
  // tự báo kết quả bằng webhook (support/payments.ts, M4 plan D-11).
  NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY: 'pk_test_e2e_not_a_real_key',
};

await run('pnpm', ['build'], { cwd, env });

// `output: 'standalone'` (bản sẽ đóng Docker ở M5): server.js không kèm file tĩnh, phải tự chép vào.
const standalone = `${cwd}/.next/standalone`;
await cp(`${cwd}/.next/static`, `${standalone}/.next/static`, { recursive: true });
if (existsSync(`${cwd}/public`)) {
  await cp(`${cwd}/public`, `${standalone}/public`, { recursive: true });
}
await run('node', ['server.js'], {
  cwd: standalone,
  shell: false,
  env: { ...env, PORT: String(FRONTEND_PORT), HOSTNAME: 'localhost' },
});

import { defineConfig, devices } from '@playwright/test';
import { BACKEND_URL, FRONTEND_URL } from './scripts/stack.mjs';

const ci = !!process.env.CI;
// CI: in log của Maven, Next để biết vì sao server không lên; ở máy thì chỉ in lỗi.
const stdout = ci ? 'pipe' : 'ignore';

/**
 * E2E (QA-02, docs/09 §5). Playwright tự dựng cả hệ thống: PostgreSQL trống, kho ảnh, backend (jar), frontend
 * (bản production), rồi `support/global-setup.ts` nạp dữ liệu cố định.
 */
export default defineConfig({
  testDir: './tests',
  globalSetup: './support/global-setup.ts',
  // Test dùng chung một DB và có test kiểm đúng số tồn kho: chạy lần lượt.
  workers: 1,
  fullyParallel: false,
  forbidOnly: ci,
  // Không chạy lại cho xanh: test lúc đỏ lúc xanh là lỗi phải sửa (M4 plan §8).
  retries: 0,
  timeout: 45_000,
  expect: { timeout: 10_000 },
  reporter: ci
    ? [['github'], ['html', { open: 'never' }]]
    : [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: FRONTEND_URL,
    locale: 'vi-VN',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [
    {
      name: 'chromium',
      // E2E_CHANNEL=msedge|chrome: dùng trình duyệt có sẵn trên máy, khỏi tải Chromium
      use: { ...devices['Desktop Chrome'], channel: process.env.E2E_CHANNEL },
    },
  ],
  webServer: [
    {
      name: 'backend',
      command: 'node scripts/start-backend.mjs',
      url: `${BACKEND_URL}/actuator/health`,
      timeout: 300_000,
      reuseExistingServer: !ci,
      stdout,
      stderr: 'pipe',
    },
    {
      name: 'frontend',
      command: 'node scripts/start-frontend.mjs',
      // trang không đọc backend: đọc lúc DB còn trống thì Next cache luôn menu rỗng
      url: `${FRONTEND_URL}/robots.txt`,
      timeout: 300_000,
      reuseExistingServer: !ci,
      stdout,
      stderr: 'pipe',
    },
  ],
});

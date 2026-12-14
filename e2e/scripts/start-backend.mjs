// Dựng PostgreSQL trống, đóng gói backend rồi chạy jar (Playwright gọi file này, xem
// playwright.config.ts). Chạy jar thay vì spring-boot:run: tắt là tắt hẳn, không còn tiến trình con.
import { readdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { run } from './run.mjs';
import { BACKEND_PORT, DATABASE, FRONTEND_URL } from './stack.mjs';

const e2e = fileURLToPath(new URL('..', import.meta.url));
const backend = fileURLToPath(new URL('../../backend', import.meta.url));

await run('docker', ['compose', 'up', '-d', '--wait', '--force-recreate'], { cwd: e2e });

const mvnw = process.platform === 'win32' ? 'mvnw.cmd' : './mvnw';
await run(mvnw, ['-q', '-B', '-ntp', '-DskipTests', '-Dspotless.check.skip=true', 'package'], {
  cwd: backend,
});
const jar = readdirSync(`${backend}/target`).find((file) =>
  /^strideshop-backend-.*\.jar$/.test(file),
);
if (!jar) throw new Error('No strideshop-backend jar in backend/target');

await run('java', ['-jar', `target/${jar}`], {
  cwd: backend,
  shell: false,
  env: {
    ...process.env,
    PORT: String(BACKEND_PORT),
    SPRING_DATASOURCE_URL: `jdbc:postgresql://${DATABASE.host}:${DATABASE.port}/${DATABASE.database}`,
    SPRING_DATASOURCE_USERNAME: DATABASE.user,
    SPRING_DATASOURCE_PASSWORD: DATABASE.password,
    SPRING_PROFILES_ACTIVE: '',
    // khóa ký access token chỉ cho lượt chạy này (AUTH-02)
    STRIDESHOP_AUTH_GENERATEMISSINGKEY: 'true',
    AUTH_ALLOWED_ORIGINS: FRONTEND_URL,
    // rỗng → cổng thanh toán giả: E2E không bao giờ gọi Stripe (M4 plan D-11)
    STRIPE_SECRET_KEY: '',
    STRIPE_WEBHOOK_SECRET: '',
  },
});

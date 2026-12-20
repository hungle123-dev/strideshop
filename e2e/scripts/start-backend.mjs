// Dựng PostgreSQL trống, RabbitMQ và kho ảnh, đóng gói backend rồi chạy jar (Playwright gọi file này, xem
// playwright.config.ts). Chạy jar thay vì spring-boot:run: tắt là tắt hẳn, không còn tiến trình con.
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { run } from './run.mjs';
import {
  BACKEND_PORT,
  DATABASE,
  FRONTEND_URL,
  IMAGES,
  RABBITMQ_PORT,
  WEBHOOK_SECRET,
} from './stack.mjs';

const e2e = fileURLToPath(new URL('..', import.meta.url));
const backend = fileURLToPath(new URL('../../backend', import.meta.url));

await run('docker', ['compose', 'up', '-d', '--wait', '--force-recreate'], { cwd: e2e });

const mvnw = process.platform === 'win32' ? 'mvnw.cmd' : './mvnw';
await run(mvnw, ['-q', '-B', '-ntp', '-DskipTests', '-Dspotless.check.skip=true', 'package'], {
  cwd: backend,
});
// Đúng phiên bản trong pom: target/ ở máy dev còn jar của các phiên bản trước.
const pom = readFileSync(`${backend}/pom.xml`, 'utf8');
const version = /<artifactId>strideshop-backend<\/artifactId>\s*<version>(.+?)<\/version>/.exec(
  pom,
)?.[1];
if (!version) throw new Error('No strideshop-backend version in backend/pom.xml');

await run('java', ['-jar', `target/strideshop-backend-${version}.jar`], {
  cwd: backend,
  shell: false,
  env: {
    ...process.env,
    PORT: String(BACKEND_PORT),
    SPRING_DATASOURCE_URL: `jdbc:postgresql://${DATABASE.host}:${DATABASE.port}/${DATABASE.database}`,
    SPRING_DATASOURCE_USERNAME: DATABASE.user,
    SPRING_DATASOURCE_PASSWORD: DATABASE.password,
    RABBITMQ_HOST: 'localhost',
    RABBITMQ_PORT: String(RABBITMQ_PORT),
    RABBITMQ_USERNAME: 'app',
    RABBITMQ_PASSWORD: 'app',
    SPRING_PROFILES_ACTIVE: '',
    // khóa ký access token chỉ cho lượt chạy này (AUTH-02)
    STRIDESHOP_AUTH_GENERATEMISSINGKEY: 'true',
    // E2E chạy http://localhost; mọi môi trường khác giữ mặc định Secure (review M4 R-2)
    STRIDESHOP_WEB_COOKIESECURE: 'false',
    AUTH_ALLOWED_ORIGINS: FRONTEND_URL,
    WEB_BASE_URL: FRONTEND_URL,
    MAIL_HOST: '127.0.0.1',
    MAIL_PORT: '11225',
    // rỗng → cổng thanh toán giả: E2E không bao giờ gọi Stripe (M4 plan D-11)
    STRIPE_SECRET_KEY: '',
    // test tự ký webhook "đã trả", "bị từ chối" bằng secret này (support/payments.ts)
    STRIPE_WEBHOOK_SECRET: WEBHOOK_SECRET,
    // admin tải ảnh thật lên (E2E-06)
    IMAGE_S3_ENDPOINT: IMAGES.endpoint,
    IMAGE_S3_UPLOAD_ENDPOINT: '',
    IMAGE_S3_BUCKET: IMAGES.bucket,
    IMAGE_S3_ACCESS_KEY_ID: IMAGES.accessKeyId,
    IMAGE_S3_SECRET_ACCESS_KEY: IMAGES.secretAccessKey,
  },
});

/** Cổng và địa chỉ của bộ E2E: khác cổng dev (8080/8081, 3000, 55432) để chạy song song được. */
export const BACKEND_PORT = 8180;
export const FRONTEND_PORT = 3100;
export const BACKEND_URL = `http://localhost:${BACKEND_PORT}`;
export const FRONTEND_URL = `http://localhost:${FRONTEND_PORT}`;
export const DATABASE = {
  host: 'localhost',
  port: 55440,
  database: 'strideshop_e2e',
  user: 'app',
  password: 'app',
};
/** RabbitMQ của lượt chạy (docker-compose.yml). */
export const RABBITMQ_PORT = 55672;
/** Kho ảnh của lượt chạy (SeaweedFS, docker-compose.yml); khóa khớp `infra/docker/seaweedfs/s3.json`. */
export const IMAGES = {
  endpoint: 'http://localhost:8340',
  bucket: 'strideshop-images',
  accessKeyId: 'strideshop-dev',
  secretAccessKey: 'strideshop-dev-secret',
};
/** Secret ký webhook Stripe của lượt chạy E2E: helper ký bằng nó thay Stripe (M4 plan D-11). */
export const WEBHOOK_SECRET = 'whsec_e2e_strideshop';

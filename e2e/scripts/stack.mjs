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

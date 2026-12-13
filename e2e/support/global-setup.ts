import { readFile } from 'node:fs/promises';
import { withDb } from './db.ts';

/**
 * Chạy sau khi backend đã lên (Flyway đã tạo bảng) và trước mọi test: xóa sạch, nạp dữ liệu cố định.
 */
export default async function globalSetup() {
  const sql = await readFile(new URL('./fixtures.sql', import.meta.url), 'utf8');
  await withDb((db) => db.query(sql));
}

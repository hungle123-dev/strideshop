import { execFileSync } from 'node:child_process';
import { readFile } from 'node:fs/promises';
import { withDb } from './db.ts';

/**
 * Chạy sau khi backend đã lên (Flyway đã tạo bảng) và trước mọi test: xóa sạch, nạp dữ liệu cố định.
 */
export default async function globalSetup() {
  const sql = await readFile(new URL('./fixtures.sql', import.meta.url), 'utf8');
  await withDb((db) => db.query(sql));

  // Đo bản production ngay sau seed. Test mua hàng và quản trị bên dưới sẽ thay đổi dữ liệu.
  if (process.env.CHECK_LIGHTHOUSE === '1') {
    // Nạp cache server trước khi đo. Mỗi lượt Lighthouse vẫn dùng trình duyệt mới.
    for (const path of ['/categories/men-shoes', '/products/aero-runner/AERO1']) {
      const response = await fetch('http://localhost:3100' + path);
      if (!response.ok) throw new Error(path + ' HTTP ' + response.status);
      await response.text();
    }
    for (const step of ['collect', 'assert']) {
      execFileSync('pnpm', ['dlx', '@lhci/cli@0.15.1', step], {
        stdio: 'inherit',
        shell: process.platform === 'win32',
      });
    }
  }
}

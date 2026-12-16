import { expect, request, type Page } from '@playwright/test';
import { BACKEND_URL } from '../scripts/stack.mjs';
import { withDb } from './db.ts';
import { PASSWORD, fillForm, newEmail } from './shop.ts';

/**
 * Đăng nhập vào `/admin` bằng một tài khoản nhân viên mới, trả email.
 *
 * Không có API nào nâng quyền tài khoản (ADMIN đầu tiên tạo bằng biến môi trường lúc khởi động), nên
 * đăng ký như khách rồi đổi vai trò trong DB. Đổi **trước** khi đăng nhập: vai trò nằm trong token.
 */
export async function signInAs(
  role: 'ADMIN' | 'STAFF',
  page: Page,
  path: '/admin/products' | '/admin/orders',
): Promise<string> {
  const email = newEmail(role.toLowerCase());
  const api = await request.newContext({ baseURL: BACKEND_URL });
  const response = await api.post('/api/v1/auth/register', { data: { email, password: PASSWORD } });
  expect(response.ok(), await response.text()).toBe(true);
  await api.dispose();
  await withDb(async (db) => {
    const { rowCount } = await db.query('UPDATE identity.account SET role = $1 WHERE email = $2', [
      role,
      email,
    ]);
    if (rowCount !== 1) throw new Error(`No account ${email}`);
  });

  await page.goto(path); // chưa đăng nhập: sang trang đăng nhập, xong thì quay lại đúng trang này
  await fillForm(page, email, 'Đăng nhập');
  await expect(page).toHaveURL(new RegExp(`${path}$`));
  return email;
}

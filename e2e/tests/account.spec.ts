import { expect, test, type Page } from '@playwright/test';

/** WEB-12: phiên đăng nhập trên trình duyệt thật, với cookie và `navigator.locks` thật. */

const PASSWORD = 'giay chay bo 42';
/** Mỗi lượt chạy một tài khoản, để chạy lặp (`--repeat-each`) không đụng email cũ. */
const newEmail = (name: string) => `${name}-${Date.now()}@example.com`;
// exact: nút đang gửi là "Đang tạo tài khoản…", khớp một phần chữ thì trúng cả nó
const menu = (page: Page) => page.getByRole('button', { name: 'Tài khoản', exact: true });
const signInLink = (page: Page) =>
  page.getByRole('banner').getByRole('link', { name: 'Đăng nhập' });

// Theo vai trò: Next giữ form vừa rời đi (ẩn) trong DOM, tìm theo nhãn sẽ trúng cả hai
const field = (page: Page, name: string) => page.getByRole('textbox', { name, exact: true });

async function fillForm(page: Page, email: string, button: string) {
  // chờ đúng trang: form kia cũng có hai ô này, điền sớm là điền nhầm form sắp ẩn đi
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(button);
  await field(page, 'Email').fill(email);
  await field(page, 'Mật khẩu').fill(PASSWORD);
  if (button === 'Đăng ký') await field(page, 'Nhập lại mật khẩu').fill(PASSWORD);
  await page.getByRole('main').getByRole('button', { name: button }).click();
}

test('đăng ký → tải lại trang vẫn đăng nhập → đăng xuất → đăng nhập lại', async ({
  page,
  context,
}) => {
  const email = newEmail('an');
  await test.step('Đăng ký từ trang đang xem, xong quay lại đúng trang đó', async () => {
    await page.goto('/categories/men-shoes?color=black');
    await signInLink(page).click();
    await page.getByRole('main').getByRole('link', { name: 'Đăng ký' }).click();
    await fillForm(page, email, 'Đăng ký');
    await expect(page).toHaveURL(/\/categories\/men-shoes\?color=black$/);
    await expect(menu(page)).toBeVisible();
  });

  await test.step('JavaScript không đọc được token nào', async () => {
    const readable = await page.evaluate(() =>
      JSON.stringify([document.cookie, { ...localStorage }, { ...sessionStorage }]),
    );
    expect(readable).toContain('signed_in=1');
    expect(readable).not.toContain('refresh_token');
    expect(readable).not.toContain('eyJ'); // mọi JWT bắt đầu như vậy
    const refresh = (await context.cookies()).find((c) => c.name === 'refresh_token');
    expect(refresh).toMatchObject({ httpOnly: true, sameSite: 'Strict', path: '/api/v1/auth' });
  });

  await test.step('Tải lại trang: vẫn đăng nhập', async () => {
    await page.reload();
    await expect(menu(page)).toBeVisible();
  });

  await test.step('Đăng xuất: tab kia cũng ra theo, tải lại vẫn là khách', async () => {
    const other = await context.newPage();
    await other.goto('/');
    await expect(menu(other)).toBeVisible();

    await menu(page).click();
    await expect(page.getByText(email)).toBeVisible();
    await page.getByRole('menuitem', { name: 'Đăng xuất' }).click();

    await expect(signInLink(page)).toBeVisible();
    await expect(signInLink(other)).toBeVisible();
    await page.reload();
    await expect(signInLink(page)).toBeVisible();
    await other.close();
  });

  await test.step('Sai mật khẩu thì báo lỗi, đúng thì vào được', async () => {
    await signInLink(page).click();
    await field(page, 'Email').fill(email);
    await field(page, 'Mật khẩu').fill('mot mat khau khac');
    await page.getByRole('main').getByRole('button', { name: 'Đăng nhập' }).click();
    await expect(page.getByText('Email hoặc mật khẩu không đúng.')).toBeVisible();

    await fillForm(page, email, 'Đăng nhập');
    await expect(menu(page)).toBeVisible();
  });
});

test('nhiều tab cùng tải lại một lúc: không tab nào bị đăng xuất', async ({ page, context }) => {
  await page.goto('/register');
  await fillForm(page, newEmail('binh'), 'Đăng ký');
  await expect(menu(page)).toBeVisible();

  const refreshes: number[] = [];
  context.on('response', (response) => {
    if (response.url().endsWith('/auth/refresh')) refreshes.push(response.status());
  });
  const tabs = [page, await context.newPage(), await context.newPage(), await context.newPage()];
  await Promise.all(tabs.map((tab) => tab.goto('/')));
  await Promise.all(tabs.map((tab) => expect(menu(tab)).toBeVisible()));

  expect(refreshes).toEqual([200, 200, 200, 200]); // xếp hàng nên không có 409
});

test('link đăng nhập kèm next trỏ ra ngoài: vẫn ở lại shop', async ({ page, baseURL }) => {
  await page.goto('/register?next=https://example.com/trang-gia');
  await fillForm(page, newEmail('chi'), 'Đăng ký');
  await expect(menu(page)).toBeVisible();
  await expect(page).toHaveURL(`${baseURL}/`);
});

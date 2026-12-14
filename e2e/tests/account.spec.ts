import { expect, test, type Page } from '@playwright/test';

/** WEB-12, CART-05: phiên đăng nhập trên trình duyệt thật, với cookie và `navigator.locks` thật. */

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

/** Số trên mini-cart; 0 thì nhãn không có số. */
const cartLink = (page: Page, count: number) =>
  page.getByRole('banner').getByRole('link', {
    name: count === 0 ? 'Giỏ hàng' : `Giỏ hàng, ${count} sản phẩm`,
    exact: true,
  });

async function addToCart(page: Page, size: string, times: number, startingFrom = 0) {
  await page.goto('/products/aero-runner/AERO1');
  await page.getByRole('radio', { name: size, exact: true }).click();
  for (let i = 1; i <= times; i++) {
    // Số trên mini-cart tăng trước khi server trả lời. Bấm tiếp ngay lúc khách chưa có cookie giỏ thì
    // server tạo hai giỏ (TD-22), nên chờ lượt này lưu xong.
    const saved = page.waitForResponse((r) => r.url().endsWith('/cart/items') && r.ok());
    await page.getByRole('button', { name: 'Thêm vào giỏ' }).click();
    await saved;
    await expect(cartLink(page, startingFrom + i)).toBeVisible();
  }
}

test('CART-05: giỏ khách vãng lai theo vào tài khoản, đăng xuất thì không ai thấy', async ({
  page,
  context,
  browser,
}) => {
  const email = newEmail('lan');

  await test.step('Khách bỏ 3 đôi vào giỏ, tới giỏ rồi đăng ký: giỏ còn nguyên', async () => {
    await addToCart(page, '42', 3);
    await page.goto('/cart');
    await signInLink(page).click();
    await page.getByRole('main').getByRole('link', { name: 'Đăng ký' }).click();
    await fillForm(page, email, 'Đăng ký');
    await expect(page).toHaveURL(/\/cart$/);
    await expect(cartLink(page, 3)).toBeVisible();
    await expect(page.getByRole('main').getByRole('link', { name: 'Aero Runner' })).toBeVisible();
    expect((await context.cookies()).map((c) => c.name)).not.toContain('cart_id');
  });

  await test.step('Đăng xuất: máy này không còn thấy giỏ', async () => {
    await menu(page).click();
    await page.getByRole('menuitem', { name: 'Đăng xuất' }).click();
    await expect(signInLink(page)).toBeVisible();
    await expect(cartLink(page, 0)).toBeVisible();
  });

  await test.step('Máy khác có sẵn 4 đôi cùng size: cộng lại, cắt còn 5 và nói cho khách', async () => {
    const phone = await browser.newContext();
    const other = await phone.newPage();
    await addToCart(other, '42', 4);
    await signInLink(other).click();
    await fillForm(other, email, 'Đăng nhập');
    await expect(other.getByText('Giỏ hàng nhận tối đa 5 sản phẩm mỗi size')).toBeVisible();
    await expect(other.getByText('Aero Runner (size 42)')).toBeVisible();
    await expect(cartLink(other, 5)).toBeVisible();

    await other.reload(); // đọc lại từ server, không phải số đang nhớ
    await expect(cartLink(other, 5)).toBeVisible();
    await phone.close();
  });
});

test('ORD-08: thành viên đặt đơn được miễn phí giao hàng, đăng xuất thì đơn không mở được nữa', async ({
  page,
}) => {
  await page.goto('/register');
  await fillForm(page, newEmail('dung'), 'Đăng ký');
  await expect(menu(page)).toBeVisible();
  await addToCart(page, '42', 1);

  await test.step('Đặt đơn COD: 900.000 tiền hàng, không có phí giao', async () => {
    await page.goto('/checkout');
    await page.getByLabel('Email').fill('dung@example.com');
    await page.getByLabel('Họ và tên').fill('Tran Van Dung');
    await page.getByLabel('Số điện thoại').fill('0901234567');
    await page.getByLabel('Địa chỉ', { exact: true }).fill('1 Duong ABC');
    await page.getByLabel('Tỉnh/Thành phố').fill('Ha Noi');
    await page.getByRole('button', { name: 'Tiếp tục' }).click();
    await page.getByRole('button', { name: 'Tiếp tục' }).click();
    await page.getByRole('radio', { name: /Thanh toán khi nhận hàng/ }).click();
    await page.getByRole('button', { name: 'Đặt hàng', exact: true }).click();
    await expect(page).toHaveURL(/\/checkout\/confirmation\/SS-/);
    await expect(page.getByRole('complementary', { name: 'Đơn hàng' })).toContainText(
      /Tổng cộng\s*900\.000\s₫/,
    );
  });

  const confirmation = page.url();

  await test.step('Tải lại trang xác nhận: vẫn mở được bằng tài khoản', async () => {
    await page.reload();
    await expect(page.getByText('Tran Van Dung')).toBeVisible();
  });

  await test.step('Từ trang khác domain quay về, như sau 3-D Secure: vẫn mở được', async () => {
    await page.route('https://bank.example/**', (route) =>
      route.fulfill({
        contentType: 'text/html; charset=utf-8',
        body: `<a href="${confirmation}">Về shop</a>`,
      }),
    );
    await page.goto('https://bank.example/3ds');
    await page.getByRole('link', { name: 'Về shop' }).click();
    await expect(page).toHaveURL(confirmation);
    await expect(page.getByText('Tran Van Dung')).toBeVisible();
  });

  await test.step('Đăng xuất: người sau trên máy này không mở được đơn', async () => {
    await menu(page).click();
    await page.getByRole('menuitem', { name: 'Đăng xuất' }).click();
    await expect(signInLink(page)).toBeVisible();
    const refused = page.waitForResponse((r) => r.url().includes('/checkout/orders/SS-'));
    await page.goto(confirmation);
    expect((await refused).status()).toBe(404);
    await expect(page.getByText('Tran Van Dung')).toHaveCount(0);
  });
});

test('link đăng nhập kèm next trỏ ra ngoài: vẫn ở lại shop', async ({ page, baseURL }) => {
  await page.goto('/register?next=https://example.com/trang-gia');
  await fillForm(page, newEmail('chi'), 'Đăng ký');
  await expect(menu(page)).toBeVisible();
  await expect(page).toHaveURL(`${baseURL}/`);
});

import { expect, type Page } from '@playwright/test';

/** Thao tác trên web dùng chung cho các spec: đăng ký/đăng nhập, giỏ, điền địa chỉ. */

export const PASSWORD = 'giay chay bo 42';
/** Mỗi lượt chạy một tài khoản, để chạy lặp (`--repeat-each`) không đụng email cũ. */
export const newEmail = (name: string) => `${name}-${Date.now()}@example.com`;
// exact: nút đang gửi là "Đang tạo tài khoản…", khớp một phần chữ thì trúng cả nó
export const menu = (page: Page) => page.getByRole('button', { name: 'Tài khoản', exact: true });
export const signInLink = (page: Page) =>
  page.getByRole('banner').getByRole('link', { name: 'Đăng nhập' });

// Theo vai trò: Next giữ form vừa rời đi (ẩn) trong DOM, tìm theo nhãn sẽ trúng cả hai
export const field = (page: Page, name: string) => page.getByRole('textbox', { name, exact: true });

export async function fillForm(page: Page, email: string, button: string) {
  // chờ đúng trang: form kia cũng có hai ô này, điền sớm là điền nhầm form sắp ẩn đi
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(button);
  await field(page, 'Email').fill(email);
  await field(page, 'Mật khẩu').fill(PASSWORD);
  if (button === 'Đăng ký') await field(page, 'Nhập lại mật khẩu').fill(PASSWORD);
  await page.getByRole('main').getByRole('button', { name: button }).click();
}

/** Số trên mini-cart; 0 thì nhãn không có số. */
export const cartLink = (page: Page, count: number) =>
  page.getByRole('banner').getByRole('link', {
    name: count === 0 ? 'Giỏ hàng' : `Giỏ hàng, ${count} sản phẩm`,
    exact: true,
  });

export async function addToCart(page: Page, size: string, times: number, startingFrom = 0) {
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

/** Bước 1 của checkout: điền người nhận (ô nào đã điền sẵn thì giữ) rồi qua bước giao hàng. */
export async function fillContact(page: Page, email?: string) {
  if (email) await page.getByLabel('Email').fill(email);
  await page.getByLabel('Họ và tên').fill('Nguyen Van An');
  await page.getByLabel('Số điện thoại').fill('0901234567');
  await page.getByLabel('Địa chỉ', { exact: true }).fill('1 Duong ABC');
  await page.getByLabel('Phường/Xã').fill('Phuong Ben Nghe');
  await page.getByLabel('Tỉnh/Thành phố').fill('Ha Noi');
}

/**
 * Từ bước 1 đã điền xong: sang bước thanh toán (REV-07: hai bước), chọn cách trả, bấm đặt. Chờ sang
 * đúng bước rồi mới bấm tiếp: bấm "Tiếp tục" lúc bước 1 còn đang kiểm form thì lần bấm sau rơi
 * vào bước 1 (U-15). Trả mã đơn.
 */
export async function placeOrder(page: Page, method: 'COD' | 'CARD'): Promise<string> {
  await page.getByRole('button', { name: 'Tiếp tục' }).click();
  await expect(page).toHaveURL(/step=2/);
  const label = method === 'COD' ? /Thanh toán khi nhận hàng/ : /Thẻ tín dụng/;
  await page.getByRole('radio', { name: label }).click();
  const submit = method === 'COD' ? 'Đặt hàng' : 'Tiếp tục tới thanh toán';
  await page.getByRole('button', { name: submit, exact: true }).click();
  // đơn thẻ sang trang nhập thẻ, đơn COD sang trang xác nhận; cả hai kết thúc bằng mã đơn
  await expect(page).toHaveURL(/\/checkout\/(payment|confirmation)\/SS-\d{4}-\d{6}$/);
  return page.url().split('/').at(-1)!;
}

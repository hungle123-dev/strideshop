import { expect, test } from '@playwright/test';
import { stockOf } from '../support/db.ts';
import { openPayment, orderStatusOf, paymentSucceeded, signedInApi } from '../support/payments.ts';
import {
  PASSWORD,
  addToCart,
  cartLink,
  fillContact,
  fillForm,
  menu,
  newEmail,
  placeOrder,
  signInLink,
} from '../support/shop.ts';

/** E2E-03, E2E-05 (docs/09 §5): thành viên mua bằng địa chỉ đã lưu, hủy đơn đã trả. */

test('E2E-03: lưu địa chỉ, mua lúc chưa đăng nhập, đăng nhập thì giỏ theo vào và địa chỉ điền sẵn', async ({
  page,
}) => {
  const email = newEmail('mai');

  await test.step('Đăng ký, lưu một địa chỉ vào sổ', async () => {
    await page.goto('/register');
    await fillForm(page, email, 'Đăng ký');
    await menu(page).click();
    await page.getByRole('menuitem', { name: 'Sổ địa chỉ' }).click();
    await expect(page).toHaveURL(/\/account\/addresses$/);

    await page.getByRole('button', { name: 'Thêm địa chỉ' }).click();
    const form = page.getByRole('form', { name: 'Địa chỉ mới' });
    await form.getByLabel('Họ và tên').fill('Pham Thi Mai');
    // gõ kiểu nào cũng được, sổ lưu dạng chuẩn để đặt đơn được
    await form.getByLabel('Số điện thoại').fill('+84 912 345 678');
    await form.getByLabel('Địa chỉ', { exact: true }).fill('12 Tran Hung Dao');
    await form.getByLabel('Phường/Xã').fill('Phuong Phu Hoi');
    await form.getByLabel('Tỉnh/Thành phố').fill('Hue');
    await form.getByRole('button', { name: 'Lưu địa chỉ' }).click();

    const book = page.getByRole('main').getByRole('listitem');
    await expect(book).toHaveCount(1);
    await expect(book).toContainText('Pham Thi Mai');
    await expect(book).toContainText('Mặc định'); // địa chỉ đầu tiên tự thành mặc định
  });

  await test.step('Đăng xuất, bỏ 2 đôi vào giỏ như khách vãng lai', async () => {
    await menu(page).click();
    await page.getByRole('menuitem', { name: 'Đăng xuất' }).click();
    await expect(signInLink(page)).toBeVisible();
    await addToCart(page, '42', 2);
  });

  await test.step('Đăng nhập: giỏ theo vào tài khoản', async () => {
    await signInLink(page).click();
    await fillForm(page, email, 'Đăng nhập');
    await expect(menu(page)).toBeVisible();
    await expect(cartLink(page, 2)).toBeVisible();
  });

  await test.step('Thanh toán: địa chỉ mặc định đã điền sẵn, không gõ lại', async () => {
    await cartLink(page, 2).click();
    await page.getByRole('link', { name: 'Thanh toán' }).click();
    await expect(page.getByLabel('Email')).toHaveValue(email);
    await expect(page.getByLabel('Địa chỉ đã lưu').locator('option:checked')).toHaveText(
      /^Pham Thi Mai.*\(mặc định\)$/,
    );
    await expect(page.getByLabel('Họ và tên')).toHaveValue('Pham Thi Mai');
    await expect(page.getByLabel('Số điện thoại')).toHaveValue('0912345678');
    await expect(page.getByLabel('Địa chỉ', { exact: true })).toHaveValue('12 Tran Hung Dao');
    await expect(page.getByLabel('Phường/Xã')).toHaveValue('Phuong Phu Hoi');
    await expect(page.getByLabel('Tỉnh/Thành phố')).toHaveValue('Hue');
    await placeOrder(page, 'COD');
  });

  await test.step('Đơn giao tới địa chỉ đã lưu, thành viên không mất phí giao', async () => {
    const summary = page.getByRole('complementary', { name: 'Đơn hàng' });
    await expect(page.getByRole('main')).toContainText('Pham Thi Mai');
    await expect(summary).toContainText(/Tổng cộng\s*1\.800\.000\s₫/);
  });
});

test('E2E-05: thành viên hủy đơn đã trả thẻ: đơn hủy, tiền hoàn, hàng về kho', async ({ page }) => {
  const email = newEmail('khoa');
  const before = await stockOf('AERO1-420');

  await page.goto('/register');
  await fillForm(page, email, 'Đăng ký');
  await expect(menu(page)).toBeVisible();
  await addToCart(page, '42', 1);

  const orderNumber = await test.step('Đặt đơn thẻ, Stripe báo đã thu tiền', async () => {
    await page.goto('/checkout');
    await fillContact(page);
    const number = await placeOrder(page, 'CARD');
    const api = await signedInApi(email, PASSWORD);
    try {
      await paymentSucceeded(await openPayment(api, number));
    } finally {
      await api.dispose();
    }
    expect(await stockOf('AERO1-420')).toEqual({
      onHand: before.onHand - 1,
      reserved: before.reserved,
    });
    return number;
  });

  await test.step('Trang đơn: đã thanh toán, hủy sau khi xác nhận lại', async () => {
    await page.goto(`/account/orders/${orderNumber}`);
    await expect(page.getByRole('main')).toContainText('Đã thanh toán');

    await page.getByRole('button', { name: 'Hủy đơn hàng' }).click();
    const dialog = page.getByRole('alertdialog');
    await expect(dialog).toContainText('Số tiền bạn đã trả sẽ được hoàn về thẻ.');
    await dialog.getByRole('button', { name: 'Hủy đơn' }).click();

    await expect(page.getByText('Đã hủy đơn hàng.')).toBeVisible();
    await expect(page.getByRole('main')).toContainText('Đã hủy');
    await expect(page.getByRole('button', { name: 'Hủy đơn hàng' })).toHaveCount(0);
  });

  await test.step('Tiền hoàn về thẻ (sau commit), hàng về kho đúng một lần', async () => {
    // hoàn tiền gọi cổng sau khi đơn đã hủy (D-8): tải lại tới khi trang báo xong
    await expect(async () => {
      await page.reload();
      await expect(page.getByRole('main')).toContainText('Đã hoàn tiền', { timeout: 2_000 });
    }).toPass({ timeout: 15_000 });
    expect(await orderStatusOf(orderNumber)).toBe('CANCELLED');
    expect(await stockOf('AERO1-420')).toEqual(before);
  });
});

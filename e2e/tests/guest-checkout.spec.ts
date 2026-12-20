import { expect, test } from '@playwright/test';
import { FRONTEND_URL } from '../scripts/stack.mjs';
import { stockOf } from '../support/db.ts';

/** E2E-01 (docs/09 §5), bản trả khi nhận hàng. Bản nhập thẻ Stripe chạy tay (M4 plan D-11). */
test('E2E-01: khách vãng lai tìm giày, lọc, thêm vào giỏ và đặt đơn COD', async ({ page }) => {
  const email = 'cod-' + Date.now() + '@example.com';
  const before = await stockOf('AERO1-420');

  await test.step('Trang chủ → menu Nam → Giày', async () => {
    await page.goto('/');
    await page.getByRole('button', { name: 'Nam', exact: true }).click();
    await page.getByRole('link', { name: 'Giày', exact: true }).click();
    await expect(page).toHaveURL(/\/categories\/men-shoes$/);
    await expect(page.getByRole('link', { name: 'Swift Glide' })).toBeVisible();
  });

  await test.step('Lọc màu đen và size 42: chỉ còn đúng một đôi', async () => {
    const filters = page.getByRole('complementary', { name: 'Bộ lọc' });
    await filters.getByText('Đen', { exact: true }).click();
    await expect(page).toHaveURL(/color=black/);
    await filters.getByText('42', { exact: true }).click();
    await expect(page).toHaveURL(/size=42/);

    // Swift Glide đen hết size 42, Drift Trail hết sạch, Aero Runner trắng sai màu
    await expect(page.getByRole('heading', { level: 1 })).toContainText('(1)');
    await expect(page.getByRole('link', { name: 'Swift Glide' })).toHaveCount(0);
  });

  await test.step('Trang chi tiết: chưa chọn size thì không thêm được, chọn rồi thì được', async () => {
    await page.getByRole('link', { name: 'Aero Runner' }).click();
    await expect(page).toHaveURL(/\/products\/aero-runner\/AERO1$/);

    const addToCart = page.getByRole('button', { name: 'Thêm vào giỏ' });
    await addToCart.click();
    await expect(page.getByText('Vui lòng chọn size')).toBeVisible();

    await page.getByRole('radio', { name: '42', exact: true }).click();
    await addToCart.click();
    await expect(page.getByText('Đã thêm vào giỏ hàng')).toBeVisible();
    await expect(page.getByRole('link', { name: 'Giỏ hàng, 1 sản phẩm' })).toBeVisible();
  });

  await test.step('Giỏ → thông tin giao hàng → thanh toán', async () => {
    await page.getByRole('link', { name: 'Giỏ hàng, 1 sản phẩm' }).click();
    await page.getByRole('link', { name: 'Thanh toán' }).click();

    await page.getByLabel('Email').fill(email);
    await page.getByLabel('Họ và tên').fill('Nguyen Van An');
    await page.getByLabel('Số điện thoại').fill('0901234567');
    await page.getByLabel('Địa chỉ', { exact: true }).fill('1 Duong ABC');
    await page.getByLabel('Phường/Xã').fill('Phuong Ben Nghe');
    await page.getByLabel('Tỉnh/Thành phố').fill('Ha Noi');
    await page.getByRole('button', { name: 'Tiếp tục' }).click();
    await expect(page).toHaveURL(/step=2/);

    await page.getByRole('radio', { name: /Thanh toán khi nhận hàng/ }).click();
    await page.getByRole('button', { name: 'Đặt hàng', exact: true }).click();
  });

  await test.step('Trang xác nhận: mã đơn, trạng thái, tiền; giỏ về trống', async () => {
    await expect(page).toHaveURL(/\/checkout\/confirmation\/SS-\d{4}-\d{6}$/);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Cảm ơn bạn đã đặt hàng');
    await expect(page.getByText('Đã xác nhận', { exact: true })).toBeVisible();
    // 900.000 tiền hàng + 30.000 phí giao (đơn dưới 2 triệu)
    // Tìm theo vai trò: Next giữ trang checkout cũ (ẩn) trong DOM, tìm theo chữ sẽ trúng cả hai
    await expect(page.getByRole('complementary', { name: 'Đơn hàng' })).toContainText(
      /Tổng cộng\s*930\.000\s₫/,
    );
    await expect(page.getByRole('link', { name: 'Giỏ hàng', exact: true })).toBeVisible();
  });

  await test.step('QA-05: mở thư xác nhận và tra cứu đơn trong trình duyệt không có cookie đặt hàng', async () => {
    const number = new URL(page.url()).pathname.split('/').at(-1)!;
    const inbox = 'http://127.0.0.1:18225/api/v1';
    const letter = async () => {
      const response = await page.request.get(inbox + '/search', {
        params: { query: 'to:' + email },
      });
      const { messages } = await response.json();
      return messages[0]?.ID;
    };
    await expect.poll(letter, { timeout: 20_000 }).toBeTruthy();
    const message = await page.request.get(inbox + '/message/' + (await letter()));
    const html = (await message.json()).HTML;
    const reader = await page.context().browser()!.newPage();
    try {
      await reader.setContent(html);
      const link = reader.locator('a[href*="/orders/lookup"]');
      await expect(link).toHaveAttribute('href', FRONTEND_URL + '/orders/lookup?number=' + number);
      await link.click();
      await expect(reader.getByLabel('Mã đơn hàng')).toHaveValue(number);
      await reader.getByLabel('Email lúc đặt hàng').fill(email);
      await reader.getByRole('button', { name: 'Xem đơn hàng' }).click();
      await expect(reader.getByText(/Số điện thoại và địa chỉ được che bớt/)).toBeVisible();
      await expect(reader.getByRole('main')).not.toContainText('0901234567');
    } finally {
      await reader.close();
    }
  });

  expect(await stockOf('AERO1-420')).toEqual({ onHand: before.onHand - 1, reserved: 0 });
});

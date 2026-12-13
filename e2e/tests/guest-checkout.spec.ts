import { expect, test } from '@playwright/test';
import { stockOf } from '../support/db.ts';

/** E2E-01 (docs/09 §5), bản trả khi nhận hàng. Bản nhập thẻ Stripe chạy tay (M4 plan D-11). */
test('E2E-01: khách vãng lai tìm giày, lọc, thêm vào giỏ và đặt đơn COD', async ({ page }) => {
  const before = await stockOf('AERO1-420');

  await test.step('Trang chủ → menu Men → Shoes', async () => {
    await page.goto('/');
    await page.getByRole('button', { name: 'Men', exact: true }).click();
    await page.getByRole('link', { name: 'Shoes', exact: true }).click();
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

  await test.step('Giỏ → thông tin giao hàng → giao hàng → thanh toán', async () => {
    await page.getByRole('link', { name: 'Giỏ hàng, 1 sản phẩm' }).click();
    await page.getByRole('link', { name: 'Thanh toán' }).click();

    await page.getByLabel('Email').fill('guest@example.com');
    await page.getByLabel('Họ và tên').fill('Nguyen Van An');
    await page.getByLabel('Số điện thoại').fill('0901234567');
    await page.getByLabel('Địa chỉ', { exact: true }).fill('1 Duong ABC');
    await page.getByLabel('Tỉnh/Thành phố').fill('Ha Noi');
    await page.getByRole('button', { name: 'Tiếp tục' }).click();

    await expect(page.getByRole('radio', { name: /Giao hàng tiêu chuẩn/ })).toBeChecked();
    await page.getByRole('button', { name: 'Tiếp tục' }).click();

    await page.getByRole('radio', { name: /Thanh toán khi nhận hàng/ }).click();
    await page.getByRole('button', { name: 'Đặt hàng', exact: true }).click();
  });

  await test.step('Trang xác nhận: mã đơn, trạng thái, tiền; giỏ về trống', async () => {
    await expect(page).toHaveURL(/\/checkout\/confirmation\/SS-\d{4}-\d{6}$/);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Cảm ơn bạn đã đặt hàng');
    await expect(page.getByText('Đã xác nhận, thanh toán khi nhận hàng')).toBeVisible();
    // 900.000 tiền hàng + 30.000 phí giao (đơn dưới 2 triệu)
    // Tìm theo vai trò: Next giữ trang checkout cũ (ẩn) trong DOM, tìm theo chữ sẽ trúng cả hai
    await expect(page.getByRole('complementary', { name: 'Đơn hàng' })).toContainText(
      /Tổng cộng\s*930\.000\s₫/,
    );
    await expect(page.getByRole('link', { name: 'Giỏ hàng', exact: true })).toBeVisible();
  });

  expect(await stockOf('AERO1-420')).toEqual({ onHand: before.onHand - 1, reserved: 0 });
});

import { expect, test } from '@playwright/test';
import { stockOf, withDb } from '../support/db.ts';
import { orderStatusOf } from '../support/payments.ts';
import { addToCart, cartLink, fillContact, placeOrder } from '../support/shop.ts';

test('UX-01: giỏ 320 px hiển thị đủ giá và thao tác khi đổi số lượng', async ({ page }) => {
  await addToCart(page, '42', 1);
  await page.goto('/cart');
  await page.setViewportSize({ width: 320, height: 850 });
  const remove = page.getByRole('button', { name: /Xóa Aero Runner khỏi giỏ/ });
  await expect(remove).toBeVisible();
  const line = page.getByRole('listitem').filter({ has: remove });
  await expect(line.getByText(/900.000/)).toHaveCount(1);
  await line.getByRole('link').evaluate((el) => {
    el.textContent = 'AeroRunner'.repeat(7);
  });
  for (const count of ['1', '5']) {
    if (count === '5') {
      await line.getByRole('combobox', { name: 'Số lượng' }).selectOption(count);
      await expect(line.getByText(/Thành tiền.*4.500.000/)).toBeVisible();
      await expect(line.getByText(/Đơn giá/)).toBeVisible();
      await expect(page.getByText(/Phí vận chuyển tính ở bước/)).toHaveCount(0);
    }
    await remove.scrollIntoViewIfNeeded();
    await expect(remove).toBeInViewport({ ratio: 1 });
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(
      320,
    );
  }
});

/** Size của từng dòng trong đơn, đọc thẳng DB: thứ khách thật sự nhận. */
function sizesOf(orderNumber: string): Promise<string[]> {
  return withDb(async (db) => {
    const { rows } = await db.query<{ size_label: string }>(
      `SELECT l.size_label FROM ordering.order_line l
       JOIN ordering.orders o ON o.id = l.order_id WHERE o.order_number = $1`,
      [orderNumber],
    );
    return rows.map((row) => row.size_label);
  });
}

/**
 * E2E-09 (REV-07 U-1, U-3): tab B đang ở bước thanh toán, tab A đổi size cùng giá. Trước REV-07, tab
 * B vẫn ghi size 42 mà đơn ra size 43 1/3. Giờ tab B đọc lại ngay, và đơn đúng là thứ tab B đang
 * hiện.
 */
test('E2E-09: hai tab, tab kia đổi size: tóm tắt cập nhật, đơn đúng như đang hiện', async ({
  page,
  context,
}) => {
  await addToCart(page, '42', 1);
  const checkout = await context.newPage();
  await checkout.goto('/checkout');
  await fillContact(checkout, 'hai-tab@example.com');
  await checkout.getByRole('button', { name: 'Tiếp tục' }).click();
  await expect(checkout).toHaveURL(/step=2/);
  const summary = checkout.getByRole('complementary', { name: 'Đơn hàng' });
  await expect(summary).toContainText('Size 42');

  await test.step('Tab A bỏ size 42, thêm size 43 1/3', async () => {
    await page.goto('/cart');
    await page.getByRole('button', { name: /^Xóa/ }).click();
    await expect(page.getByText('Giỏ hàng của bạn đang trống.')).toBeVisible();
    await page.goto('/products/aero-runner/AERO1');
    await page.getByRole('radio', { name: '43 1/3', exact: true }).click();
    const saved = page.waitForResponse((r) => r.url().endsWith('/cart/items') && r.ok());
    await page.getByRole('button', { name: 'Thêm vào giỏ' }).click();
    await saved;
  });

  await test.step('Tab B thấy giỏ mới mà không phải tải lại; đặt ra đúng size đó', async () => {
    await expect(summary).toContainText('Size 43 1/3');
    await checkout.getByRole('radio', { name: /Thanh toán khi nhận hàng/ }).click();
    await checkout.getByRole('button', { name: 'Đặt hàng', exact: true }).click();
    await expect(checkout).toHaveURL(/\/checkout\/confirmation\/SS-\d{4}-\d{6}$/);
    const number = checkout.url().split('/').at(-1)!;
    expect(await sizesOf(number)).toEqual(['43 1/3']);
  });
});

/**
 * E2E-10 (REV-07 Q-1, B-7, U-7): đặt bằng thẻ là đã chốt mua, hàng rời giỏ. Đổi ý sang COD: "Đổi
 * cách thanh toán" bỏ đơn chưa trả, hàng về giỏ ngay, checkout mở ra đã có hàng.
 */
test('E2E-10: đổi cách thanh toán: đơn thẻ bỏ, hàng về giỏ, đặt lại bằng COD', async ({ page }) => {
  const before = await stockOf('AERO1-420');
  await addToCart(page, '42', 1);
  await page.goto('/checkout');
  await fillContact(page, 'doi-cach-tra@example.com');
  const card = await placeOrder(page, 'CARD');
  await expect(cartLink(page, 0)).toBeVisible();

  await page.getByRole('button', { name: 'Đổi cách thanh toán' }).click();

  await expect(page).toHaveURL(/\/checkout$/);
  await expect(cartLink(page, 1)).toBeVisible();
  await expect(page.getByRole('complementary', { name: 'Đơn hàng' })).toContainText('Size 42');
  expect(await orderStatusOf(card)).toBe('CANCELLED');
  // bản nháp giữ địa chỉ vừa gõ: không phải nhập lại (Q-3)
  await expect(page.getByLabel('Họ và tên')).toHaveValue('Nguyen Van An');

  const cod = await placeOrder(page, 'COD');
  expect(await orderStatusOf(cod)).toBe('CONFIRMED_COD');
  // giữ chỗ của đơn thẻ đã nhả, đôi giày bán một lần
  expect(await stockOf('AERO1-420')).toEqual({ onHand: before.onHand - 1, reserved: 0 });
});

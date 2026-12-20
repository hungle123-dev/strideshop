import { expect, test } from '@playwright/test';

/** E2E-02 (docs/09 §5): FR-CAT-05, không mua được thứ đã hết. */
test.describe('E2E-02: hết hàng', () => {
  test('size hết hàng không chọn được, size còn hàng thì được', async ({ page }) => {
    await page.goto('/products/swift-glide/SWIFT1');
    const product = page.getByRole('main');
    await expect(product.getByText('Sắp hết hàng', { exact: true })).toBeVisible();

    const soldOut = page.getByRole('radio', { name: '42, hết hàng' });
    await expect(soldOut).toHaveAttribute('aria-disabled', 'true');
    // Playwright không bấm phần tử aria-disabled; khách thì vẫn bấm được, nên ép bấm
    await soldOut.click({ force: true });
    await expect(soldOut).not.toBeChecked();
    await page.getByRole('button', { name: 'Thêm vào giỏ' }).click();
    await expect(page.getByText('Vui lòng chọn size')).toBeVisible();

    const inStock = page.getByRole('radio', { name: '43 1/3' });
    await inStock.click();
    await expect(inStock).toBeChecked();
    await expect(page.getByRole('button', { name: 'Thêm vào giỏ' })).toBeEnabled();
  });

  test('hết mọi size: nút mua bị khóa', async ({ page }) => {
    await page.goto('/products/drift-trail/DRIFT1');
    await expect(page.getByText('Sắp hết hàng', { exact: true })).toHaveCount(0);

    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Drift Trail');
    await expect(
      page.getByRole('main').getByRole('status').filter({ hasText: 'Hết hàng' }),
    ).toBeVisible();
    await expect(page.getByRole('button', { name: 'Hết hàng', exact: true })).toBeDisabled();
    await expect(page.getByRole('button', { name: 'Thêm vào giỏ' })).toHaveCount(0);
  });
});

test('CAT-09: gợi ý sản phẩm khác trong cùng dòng và danh mục', async ({ page }) => {
  await page.goto('/products/aero-runner/AERO1');
  const rail = page.getByRole('region', { name: 'Có thể bạn cũng thích' });
  await expect(rail.getByRole('link', { name: 'Swift Glide' })).toBeVisible();
  await expect(rail.getByRole('link', { name: 'Aero Runner' })).toHaveCount(0);
  await expect(rail.getByRole('link', { name: 'Drift Trail' })).toHaveCount(0);
});

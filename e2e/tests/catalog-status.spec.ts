import { expect, test } from '@playwright/test';

for (const path of ['/categories/no-such-category', '/products/absent/ABSENT99']) {
  test('HTTP 404, noindex và đường về trang chủ cho ' + path, async ({ page }) => {
    const response = await page.goto(path);
    expect(response?.status()).toBe(404);
    expect(new URL(page.url()).pathname).toBe(path);
    await expect(page.getByRole('heading', { name: 'Không tìm thấy trang' })).toBeVisible();
    await expect(page.locator('meta[name="robots"][content*="noindex"]').first()).toBeAttached();
    await expect(page.getByRole('link', { name: 'Về trang chủ' })).toHaveAttribute('href', '/');
  });
}

test('Danh mục con và sản phẩm đang bán trả 200', async ({ request }) => {
  for (const path of ['/categories/men-shoes-running', '/products/aero-runner/AERO1']) {
    expect((await request.get(path)).status()).toBe(200);
  }
});

test('UX-01: trang chủ 390 px có hai lối mua và thấy ảnh ở màn đầu', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto('/');
  const hero = page
    .getByRole('main')
    .locator('section')
    .filter({ has: page.locator('h1') });
  await expect(hero.getByRole('heading')).toHaveText('Chạy theo nhịp riêng.');
  for (const name of ['Mua giày chạy bộ', 'Xem hàng mới']) {
    await expect(hero.getByRole('link', { name })).toBeInViewport({ ratio: 1 });
  }
  await expect(hero.locator('img')).toBeInViewport({ ratio: 0.3 });
});

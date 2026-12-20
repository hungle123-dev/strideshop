import { expect, test, type Page } from '@playwright/test';
import { withDb } from '../support/db.ts';
import { fillForm, menu, newEmail, signInLink } from '../support/shop.ts';

const heart = (page: Page, code: string) =>
  page.getByRole('button', { name: new RegExp('Yêu thích .*\\(' + code + '\\)') });
const wishlist = (page: Page, n: number) =>
  page
    .getByRole('banner')
    .getByRole('link', { name: n ? `Yêu thích, ${n} sản phẩm` : 'Yêu thích', exact: true });

test('WISH-01 • khách lưu từng phối màu, đăng ký và đăng nhập gộp không trùng', async ({
  page,
}) => {
  const email = newEmail('wish');
  await page.goto('/categories/men-shoes');
  await heart(page, 'AERO1').click();
  await expect(wishlist(page, 1)).toBeVisible();
  await expect(heart(page, 'AERO2')).toHaveAttribute('aria-pressed', 'false');
  await page.goto('/products/aero-runner/AERO1');
  await expect(heart(page, 'AERO1')).toHaveAttribute('aria-pressed', 'true');

  await signInLink(page).click();
  await page.getByRole('main').getByRole('link', { name: 'Đăng ký' }).click();
  await fillForm(page, email, 'Đăng ký');
  await expect(menu(page)).toBeVisible();
  await wishlist(page, 1).click();
  await expect(heart(page, 'AERO1')).toHaveAttribute('aria-pressed', 'true');
  expect(await page.evaluate(() => localStorage.getItem('strideshop.wishlist'))).toBeNull();

  await page.goto('/products/aero-runner/AERO2');
  const removed = page.waitForResponse(
    (r) => r.url().endsWith('/me/wishlist/AERO2') && r.request().method() === 'DELETE' && r.ok(),
  );
  await heart(page, 'AERO2').dblclick();
  await removed;
  await page.reload();
  await expect(wishlist(page, 1)).toBeVisible();
  await expect(heart(page, 'AERO2')).toHaveAttribute('aria-pressed', 'false');

  await menu(page).click();
  await page.getByRole('menuitem', { name: 'Đăng xuất' }).click();
  await expect(signInLink(page)).toBeVisible();
  await page.goto('/categories/men-shoes');
  await expect(heart(page, 'AERO1')).toHaveAttribute('aria-pressed', 'false');
  await heart(page, 'AERO1').click();
  await heart(page, 'AERO2').click();
  await expect(wishlist(page, 2)).toBeVisible();
  await signInLink(page).click();
  await fillForm(page, email, 'Đăng nhập');
  await expect(menu(page)).toBeVisible();
  await wishlist(page, 2).click();
  await expect(page).toHaveURL(/\/wishlist$/);
  await page.reload();
  await expect(heart(page, 'AERO1')).toHaveAttribute('aria-pressed', 'true');
  await expect(heart(page, 'AERO2')).toHaveAttribute('aria-pressed', 'true');
  await expect(wishlist(page, 2)).toBeVisible();
});

test('WISH-01 • phối màu ngừng bán còn trong danh sách, chỉ có thể bỏ', async ({ page }) => {
  await page.setViewportSize({ width: 320, height: 700 });
  await page.goto('/categories/men-shoes');
  await heart(page, 'SWIFT1').click();
  await expect(wishlist(page, 1)).toBeVisible();
  const hide = (hidden: boolean) =>
    withDb((db) => db.query("UPDATE catalog.colorway SET hidden=$1 WHERE code='SWIFT1'", [hidden]));
  try {
    await hide(true);
    await wishlist(page, 1).click();
    const main = page.getByRole('main');
    await expect(main.getByText('Đã ngừng bán')).toBeVisible();
    await expect(main.getByText('SWIFT1')).toBeVisible();
    await expect(main.getByRole('link')).toHaveCount(0);
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(
      320,
    );
    await heart(page, 'SWIFT1').click();
    await expect(main.getByText('Bạn chưa lưu sản phẩm nào')).toBeVisible();
  } finally {
    await hide(false);
  }
});

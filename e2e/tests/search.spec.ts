import { expect, test } from '@playwright/test';

// Flyway và job tìm kiếm chạy trước khi globalSetup nạp dữ liệu. Chờ đúng lần lập
// chỉ mục đầu tiên có sản phẩm, tránh để trang ghi nhớ kết quả trống.
test.beforeAll(async ({ request }) => {
  test.setTimeout(90_000);
  await expect
    .poll(
      async () => {
        const response = await request.get('/api/v1/products?q=aero+runner');
        return (await response.json()).totalElements;
      },
      { timeout: 75_000 },
    )
    .toBe(2);
});

test('WEB-17: Enter tìm cả từ khóa, lọc, bỏ lọc và trở về trang đầu', async ({ page }) => {
  await page.goto('/');
  const box = page.getByRole('combobox', { name: 'Tìm sản phẩm' });
  await box.click();
  await expect(box).toBeFocused();
  await box.press('Escape');
  await expect(box).not.toBeFocused();
  await box.fill('aero runner');
  await box.press('Enter');
  await expect(page).toHaveURL(/\/search\?q=aero\+runner$/);
  await expect(page.locator('meta[name="robots"]')).toHaveAttribute('content', /noindex/);
  const title = page.getByRole('heading', { level: 1 });
  await expect(title).toHaveText('Kết quả cho “aero runner” (2)');
  const filters = page.getByRole('complementary', { name: 'Bộ lọc' });
  const black = filters.getByRole('checkbox', { name: 'Đen (1)' });
  await black.press('Space');
  await expect(title).toContainText('(1)');
  await expect(black).toBeFocused();
  await expect(filters.getByRole('checkbox', { name: 'Trắng (1)' })).toBeVisible();
  await page.getByRole('combobox', { name: 'Sắp xếp' }).selectOption('price_asc');
  await expect(page).toHaveURL(/q=aero\+runner&color=black&sort=price_asc$/);
  await filters.getByRole('checkbox', { name: 'Đang giảm giá' }).check();
  await page.getByRole('link', { name: 'Bỏ bộ lọc để xem thêm sản phẩm' }).click();
  await expect(page).toHaveURL(/q=aero\+runner&sort=price_asc$/);
  await expect(title).toContainText('(2)');

  await page.goto('/search?q=aero+runner&page=2');
  await page.getByRole('link', { name: 'Về trang đầu' }).click();
  await expect(page).toHaveURL(/q=aero\+runner$/);
  await page.goto('/search?q=zzzzzzzzzz');
  await expect(page.getByRole('searchbox', { name: 'Sửa từ khóa' })).toHaveValue('zzzzzzzzzz');
  await expect(page.getByRole('link', { name: 'Xem tất cả sản phẩm' })).toHaveAttribute(
    'href',
    '/search',
  );
});

test('WEB-17: trên điện thoại số đếm đổi theo bản nháp trước khi áp dụng', async ({ page }) => {
  await page.setViewportSize({ width: 320, height: 740 });
  await page.goto('/search?q=aero+runner');
  await page.getByRole('button', { name: 'Lọc', exact: true }).click();
  const sheet = page.getByRole('dialog');
  await sheet.getByRole('checkbox', { name: 'Đen (1)' }).check();
  await expect(sheet.getByRole('checkbox', { name: 'Nam (1)' })).toBeVisible();
  await expect(page).toHaveURL(/q=aero\+runner$/);
  await sheet.getByRole('button', { name: 'Xem 1 sản phẩm' }).click();
  await expect(page).toHaveURL(/q=aero\+runner&color=black$/);
  await expect(page.getByRole('link', { name: 'Aero Runner' })).toHaveCount(1);
  expect(await page.locator('body').evaluate((el) => el.scrollWidth)).toBeLessThanOrEqual(320);
});

test('QA-05: tìm không dấu, lọc theo số đếm rồi mở đúng phối màu đã lưu', async ({ page }) => {
  await page.goto('/');
  const box = page.getByRole('combobox', { name: 'Tìm sản phẩm' });
  await box.fill('giay chay bo');
  await box.press('Enter');
  await expect(page.getByRole('heading', { level: 1 })).toContainText('giay chay bo');
  const filters = page.getByRole('complementary', { name: 'Bộ lọc' });
  await filters.getByRole('checkbox', { name: 'Trắng (1)' }).check();
  await expect(page.getByRole('heading', { level: 1 })).toContainText('(1)');
  await page.getByRole('button', { name: /Yêu thích .*[(]AERO2[)]/ }).click();
  await page.getByRole('link', { name: 'Yêu thích, 1 sản phẩm' }).click();
  await expect(page).toHaveURL(/[/]wishlist$/);
  await expect(page.getByRole('button', { name: /Yêu thích .*[(]AERO2[)]/ })).toHaveAttribute(
    'aria-pressed',
    'true',
  );
});

test('UX-01: sửa trực tiếp từ khóa không có kết quả', async ({ page }) => {
  await page.goto('/search?q=zxqv987654');
  const main = page.getByRole('main');
  await expect(main.getByRole('heading', { level: 1 })).toContainText(
    'Không tìm thấy sản phẩm cho',
  );
  const input = main.getByRole('searchbox', { name: 'Sửa từ khóa' });
  await expect(input).toHaveValue('zxqv987654');
  await input.fill('aero runner');
  await input.press('Enter');
  await expect(main.getByRole('heading', { level: 1 })).toContainText('aero runner');
});

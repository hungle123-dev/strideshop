import { expect, test } from '@playwright/test';
import { stockOf } from '../support/db.ts';
import { png } from '../support/image.ts';
import { cartLink } from '../support/shop.ts';
import { signInAs } from '../support/staff.ts';

/**
 * E2E-06 (docs/09 §5). Sản phẩm màu đỏ để không lẫn vào bộ lọc màu đen của E2E-01. Tên và mã khác nhau
 * mỗi lượt, để chạy lặp (`--repeat-each`) không trùng.
 */
test('E2E-06: admin tạo sản phẩm, nhập kho, đưa ra bán; khách thấy ngay và thêm được vào giỏ', async ({
  page: shopper,
  browser,
}) => {
  const run = Date.now().toString(36).toUpperCase().slice(-8);
  const name = `Ember Racer ${run}`;
  const code = `EM${run}`;
  const list = '/categories/men-shoes?color=red';
  const office = await browser.newContext();
  const admin = await office.newPage();
  const card = admin.getByRole('article');
  // trang danh sách vừa rời đi còn ẩn trong DOM, cũng có chữ "Bản nháp", "Đang bán": chỉ tìm ở trang đang mở
  const main = admin.getByRole('main');
  const status = (text: string) =>
    main.locator('header').filter({ visible: true }).getByText(text, { exact: true });

  await test.step('Khách mở danh sách trước: chưa có, và trang này vào cache', async () => {
    await shopper.goto(list);
    await expect(shopper.getByRole('heading', { level: 1 })).toContainText('Giày nam');
    await expect(shopper.getByRole('link', { name })).toHaveCount(0);
  });

  await test.step('Admin tạo sản phẩm', async () => {
    await admin.setViewportSize({ width: 320, height: 800 });
    await signInAs('ADMIN', admin, '/admin/products');
    await expect(admin.getByRole('link', { name: 'Xem cửa hàng' })).toBeInViewport({ ratio: 1 });
    await expect(
      admin.locator('nav a[aria-current="page"][href="/admin/products"]'),
    ).toBeInViewport({ ratio: 1 });
    await admin.setViewportSize({ width: 1280, height: 800 });
    await admin.getByRole('link', { name: 'Thêm sản phẩm' }).click();
    await expect(main.getByText(/lưu bản nháp/)).toBeVisible();
    await admin.getByRole('textbox', { name: 'Tên sản phẩm' }).fill(name);
    await admin
      .getByRole('combobox', { name: 'Danh mục' })
      .selectOption({ label: 'Nam › Giày › Giày chạy bộ' });
    await admin.getByRole('button', { name: 'Tạo và tiếp tục' }).click();
    await expect(admin.getByRole('heading', { level: 1 })).toHaveText(name);
    await expect(status('Bản nháp')).toBeVisible();
  });

  await test.step('Thêm màu, ảnh, size', async () => {
    // chưa có màu nào nên form thêm màu mở sẵn
    const form = admin.getByRole('form', { name: 'Màu mới' });
    await form.getByRole('textbox', { name: 'Mã sản phẩm' }).fill(code);
    await form.getByRole('textbox', { name: 'Tên màu' }).fill('Ember Red');
    await form.getByRole('checkbox', { name: 'Đỏ' }).check();
    await form.getByRole('textbox', { name: 'Giá bán' }).fill('1.250.000');
    await form.getByRole('button', { name: 'Thêm màu' }).click();
    await expect(card).toContainText(code);
    await expect(main.getByText(/Chọn màu để sửa giá/)).toBeVisible();

    await card
      .getByLabel(`Tải ảnh lên ${code}`)
      .setInputFiles({ name: 'ember.png', mimeType: 'image/png', buffer: png([200, 40, 30]) });
    await expect(card.getByRole('img', { name: 'Ảnh 1' })).toBeVisible();

    await card.getByRole('button', { name: 'Thêm size 42' }).click();
    await expect(card.getByRole('rowheader', { name: '42' })).toBeVisible();
  });

  await test.step('Nhập kho 7 đôi', async () => {
    await card.getByRole('button', { name: 'Nhập / sửa kho size 42' }).click();
    const dialog = admin.getByRole('alertdialog');
    await dialog.getByRole('textbox', { name: 'Số lượng' }).fill('7');
    await expect(dialog).toContainText('Trong kho: 0 → 7');
    await dialog.getByRole('textbox', { name: 'Ghi chú' }).fill('Lô đầu tiên');
    await dialog.getByRole('button', { name: 'Cập nhật kho' }).click();
    await expect(dialog).toBeHidden();
    for (const button of await card.getByRole('button').all()) {
      await expect(button).toHaveAccessibleName(/\S/);
    }
    expect(await stockOf(`${code}-42`)).toEqual({ onHand: 7, reserved: 0 });
  });

  await test.step('Đưa ra bán, trang admin báo cửa hàng bỏ bản cache', async () => {
    const refreshed = admin.waitForResponse((r) => r.url().endsWith('/refresh-shop'));
    await admin.getByRole('button', { name: 'Đưa ra bán' }).click();
    await expect(status('Đang bán')).toBeVisible();
    expect((await refreshed).status()).toBe(204);
  });

  await test.step('Khách tải lại danh sách: thấy ngay, mở ra có ảnh', async () => {
    await shopper.goto(list);
    await shopper.getByRole('link', { name }).click();
    await expect(shopper).toHaveURL(new RegExp(`/${code}$`));
    await expect(shopper.getByRole('heading', { level: 1 })).toHaveText(name);
    await expect(shopper.getByRole('main')).toContainText(/1\.250\.000\s₫/);
    // ảnh tải được thật, không chỉ có thẻ <img>
    const photo = shopper.getByRole('main').getByRole('img', { name }).first();
    await expect(photo).toBeVisible();
    await expect
      .poll(() => photo.evaluate((img: HTMLImageElement) => img.complete && img.naturalWidth > 0))
      .toBe(true);
  });

  await test.step('Chọn size, thêm vào giỏ', async () => {
    await shopper.getByRole('radio', { name: '42', exact: true }).click();
    // số trên giỏ tăng trước khi server trả lời; rời trang lúc đó thì request bị hủy
    const saved = shopper.waitForResponse((r) => r.url().endsWith('/cart/items') && r.ok());
    await shopper.getByRole('button', { name: 'Thêm vào giỏ' }).click();
    await saved;
    await expect(cartLink(shopper, 1)).toBeVisible();
    await shopper.goto('/cart'); // đọc lại từ server
    await expect(shopper.getByRole('main').getByRole('link', { name })).toBeVisible();
  });

  await office.close();
});

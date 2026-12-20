import { expect, test } from '@playwright/test';
import { stockOf } from '../support/db.ts';
import { orderStatusOf } from '../support/payments.ts';
import { addToCart, fillContact, placeOrder } from '../support/shop.ts';
import { signInAs } from '../support/staff.ts';

/** QA-04 (docs/09 §5, E2E-08): nhân viên xử lý một đơn COD từ lúc khách đặt tới lúc khách nhận. */
test('E2E-08: staff đưa đơn COD tới "Đã giao hàng" trên web, khách thấy trạng thái mới', async ({
  page: customer,
  browser,
}) => {
  const before = await stockOf('AERO1-420');
  const office = await browser.newContext();
  const staff = await office.newPage();

  const orderNumber = await test.step('Khách đặt đơn COD', async () => {
    await addToCart(customer, '42', 1);
    await customer.goto('/checkout');
    await fillContact(customer, 'khach-cod@example.com');
    return placeOrder(customer, 'COD');
  });

  await test.step('Nhân viên đăng nhập, lọc đơn đã xác nhận, mở đúng đơn', async () => {
    await signInAs('STAFF', staff, '/admin/orders');
    await staff.getByRole('link', { name: 'Mới, trả khi nhận' }).click();
    await expect(staff).toHaveURL(/status=CONFIRMED_COD/);
    await staff.getByRole('link', { name: orderNumber }).click();
    await staff.setViewportSize({ width: 320, height: 800 });
    await expect(staff.getByRole('main')).toContainText('khach-cod@example.com');
    expect(await staff.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(
      320,
    );
    await expect(staff.getByRole('button', { name: 'Bắt đầu chuẩn bị hàng' })).toBeInViewport({
      ratio: 1,
    });
  });

  await test.step('Chuẩn bị hàng → gửi đi với mã vận đơn → đã giao', async () => {
    await staff.getByRole('button', { name: 'Bắt đầu chuẩn bị hàng' }).click();
    await expect(staff.getByText('Đã chuyển đơn sang "Đang chuẩn bị hàng".')).toBeVisible();

    await staff.getByRole('button', { name: 'Giao cho vận chuyển' }).click();
    const dialog = staff.getByRole('alertdialog');
    await dialog.getByRole('textbox', { name: 'Mã vận đơn' }).fill('VN-E2E-08');
    await dialog.getByRole('button', { name: 'Xác nhận đã gửi' }).click();
    await expect(staff.getByText('Đã chuyển đơn sang "Đang giao hàng".')).toBeVisible();
    await expect(staff.getByRole('main')).toContainText('VN-E2E-08');

    await staff.getByRole('button', { name: 'Đã giao tới khách' }).click();
    await dialog.getByRole('button', { name: 'Xác nhận đã giao' }).click();
    await expect(staff.getByText('Đã chuyển đơn sang "Đã giao hàng".')).toBeVisible();
  });

  await test.step('Hết bước để làm; lịch sử ghi từng bước do nhân viên làm', async () => {
    const history = staff.getByRole('region', { name: 'Lịch sử đơn hàng' });
    await expect(history.getByRole('listitem')).toHaveText([
      /^Đã đặt hàng/,
      /^Đã xác nhận/,
      /^Đang chuẩn bị hàng · nhân viên/,
      /^Đang giao hàng · nhân viên/,
      /^Đã giao hàng · nhân viên/,
    ]);
    await expect(staff.getByRole('button', { name: 'Hủy đơn hàng' })).toHaveCount(0);
    expect(await orderStatusOf(orderNumber)).toBe('DELIVERED');
    expect(await stockOf('AERO1-420')).toEqual({ ...before, onHand: before.onHand - 1 });
  });

  await test.step('Khách tải lại trang đơn: thấy đã giao', async () => {
    await customer.reload();
    await expect(customer.getByRole('main')).toContainText('Đã giao hàng');
  });

  await test.step('Nhân viên không vào được phần sản phẩm của admin', async () => {
    await staff.goto('/admin/products');
    await expect(staff.getByText('Chỉ quản trị viên được quản lý sản phẩm.')).toBeVisible();
    await expect(staff.getByRole('link', { name: 'Thêm sản phẩm' })).toHaveCount(0);
  });

  await office.close();
});

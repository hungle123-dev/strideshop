import { expect, test } from '@playwright/test';
import { stockOf } from '../support/db.ts';
import {
  openPayment,
  orderStatusOf,
  paymentFailed,
  paymentSucceeded,
} from '../support/payments.ts';
import { addToCart, cartLink, fillContact, placeOrder } from '../support/shop.ts';

/**
 * E2E-04 (docs/09 §5), bản chạy ở CI: Stripe là helper ký webhook (M4 plan D-11). Bản nhập thẻ
 * `4000 0000 0000 0002` vào Stripe test mode chạy tay trước khi phát hành.
 */
test('E2E-04: thẻ bị từ chối thì đơn vẫn chờ, hàng vẫn giữ; trả lại lần nữa thì xong', async ({
  page,
}) => {
  const before = await stockOf('AERO1-420');

  const orderNumber = await test.step('Khách vãng lai đặt đơn thẻ', async () => {
    await addToCart(page, '42', 1);
    await page.goto('/cart');
    await page.getByRole('link', { name: 'Thanh toán' }).click();
    await fillContact(page, 'the-bi-tu-choi@example.com');
    const number = await placeOrder(page, 'CARD');
    await expect(page).toHaveURL(new RegExp(`/checkout/payment/${number}$`));
    // cổng giả: web không hiện ô nhập thẻ, Stripe trong test này là helper
    await expect(page.getByRole('heading', { name: 'Chưa thể thanh toán bằng thẻ' })).toBeVisible();
    await expect(page.getByText(/Nhập thẻ để hoàn tất/)).toHaveCount(0);
    await expect(page.getByText(/Thanh toán thẻ chưa được cấu hình/)).toBeVisible();
    // REV-07 Q-1: đặt đơn là chốt mua, dù trả bằng gì: đôi giày đã ở trong đơn, không còn trong giỏ
    await expect(cartLink(page, 0)).toBeVisible();
    return number;
  });

  const paymentIntent = await test.step('Ngân hàng từ chối thẻ', async () => {
    // cookie order_access của khách theo page.request, như trang nhập thẻ gọi
    const ref = await openPayment(page.request, orderNumber);
    await paymentFailed(ref);
    return ref;
  });

  await test.step('Đơn vẫn chờ thanh toán, hàng vẫn giữ cho khách', async () => {
    expect(await orderStatusOf(orderNumber)).toBe('PENDING_PAYMENT');
    expect(await stockOf('AERO1-420')).toEqual({
      onHand: before.onHand,
      reserved: before.reserved + 1,
    });
    await page.goto(`/checkout/confirmation/${orderNumber}`);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(
      'Đơn hàng đang chờ thanh toán',
    );
  });

  await test.step('Thử lại trên cùng lần thanh toán, lần này trả được', async () => {
    // mở lại trang nhập thẻ ra đúng PaymentIntent cũ: không có khoản thu thứ hai
    expect(await openPayment(page.request, orderNumber)).toBe(paymentIntent);
    await paymentSucceeded(paymentIntent);
    // trang đang mở tự hỏi lại server (WEB-11), không cần tải lại
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Cảm ơn bạn đã đặt hàng');
    await expect(page.getByRole('main')).toContainText('Đã thanh toán');
  });

  expect(await orderStatusOf(orderNumber)).toBe('PAID');
  expect(await stockOf('AERO1-420')).toEqual({
    onHand: before.onHand - 1,
    reserved: before.reserved,
  });
});

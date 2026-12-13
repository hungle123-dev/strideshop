import { act, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { OrderConfirmation } from '../components/order-confirmation';
import { PAYMENT_POLL_INTERVAL_MS, PAYMENT_POLL_WINDOW_MS } from '../hooks/use-checkout';
import type { OrderStatus } from '../lib/types';
import { ORDER_NUMBER, json, order, problem, spaces } from './order-fixtures';

/** Mỗi lần đọc đơn lấy trạng thái kế tiếp; hết danh sách thì giữ trạng thái cuối. */
function stubOrder(...statuses: OrderStatus[]) {
  let calls = 0;
  vi.stubGlobal(
    'fetch',
    vi.fn(async () => {
      const status = statuses[Math.min(calls, statuses.length - 1)];
      calls += 1;
      return json(order(status, status === 'CONFIRMED_COD' ? 'COD' : 'CARD'));
    }),
  );
  return () => calls;
}

const advance = (ms: number) => act(() => vi.advanceTimersByTimeAsync(ms));

describe('OrderConfirmation (WEB-11)', () => {
  beforeEach(() => vi.clearAllMocks());
  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  it('đơn COD: trạng thái, dòng hàng, tiền, địa chỉ, email; không hỏi lại', async () => {
    const calls = stubOrder('CONFIRMED_COD');
    const { client } = renderWithQueryClient(<OrderConfirmation orderNumber={ORDER_NUMBER} />);
    const invalidate = vi.spyOn(client, 'invalidateQueries');

    expect(await screen.findByText('Đã xác nhận, thanh toán khi nhận hàng')).toBeInTheDocument();
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Cảm ơn bạn đã đặt hàng');
    expect(screen.getByText('Khi nhận hàng (COD)')).toBeInTheDocument();
    expect(screen.getByText('Evo Runner')).toBeInTheDocument();
    expect(
      screen.getByText(
        (_, el) => spaces(el?.textContent ?? '') === '930.000 ₫' && el?.tagName === 'DD',
      ),
    ).toBeInTheDocument();
    expect(screen.getByText('1 Duong ABC, Phuong 1, Ha Noi')).toBeInTheDocument();
    expect(screen.getByText('Thông tin đơn hàng gửi tới guest@example.com.')).toBeInTheDocument();
    expect(calls()).toBe(1);
    // server xóa giỏ sau khi trả response: trang đọc lại giỏ (REV-03)
    await waitFor(() => expect(invalidate).toHaveBeenCalledWith({ queryKey: ['cart'] }));
  });

  it('đơn thẻ chờ webhook: tự hỏi lại tới khi PAID, rồi làm mới giỏ (server đã xóa giỏ)', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const calls = stubOrder('PENDING_PAYMENT', 'PENDING_PAYMENT', 'PAID');
    const { client } = renderWithQueryClient(<OrderConfirmation orderNumber={ORDER_NUMBER} />);
    const invalidate = vi.spyOn(client, 'invalidateQueries');

    expect(await screen.findByText('Đang chờ cổng thanh toán xác nhận…')).toBeInTheDocument();
    await advance(PAYMENT_POLL_INTERVAL_MS);
    await advance(PAYMENT_POLL_INTERVAL_MS);

    expect(await screen.findByText('Đã thanh toán')).toBeInTheDocument();
    expect(screen.queryByText('Đang chờ cổng thanh toán xác nhận…')).not.toBeInTheDocument();
    await waitFor(() => expect(invalidate).toHaveBeenCalledWith({ queryKey: ['cart'] }));

    await advance(PAYMENT_POLL_INTERVAL_MS * 3);
    expect(calls()).toBe(3); // PAID thì thôi hỏi
  });

  it('chờ quá lâu: thôi hỏi, mời tải lại hoặc quay lại nhập thẻ', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const calls = stubOrder('PENDING_PAYMENT');
    renderWithQueryClient(<OrderConfirmation orderNumber={ORDER_NUMBER} />);

    expect(await screen.findByText('Đang chờ cổng thanh toán xác nhận…')).toBeInTheDocument();
    for (let elapsed = 0; elapsed <= PAYMENT_POLL_WINDOW_MS; elapsed += PAYMENT_POLL_INTERVAL_MS) {
      await advance(PAYMENT_POLL_INTERVAL_MS);
    }

    expect(await screen.findByText(/Chưa nhận được xác nhận thanh toán/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Nhập thẻ để thanh toán' })).toHaveAttribute(
      'href',
      '/checkout/payment/SS-2026-000123',
    );
    const polled = calls();
    await advance(PAYMENT_POLL_INTERVAL_MS * 5);
    expect(calls()).toBe(polled);
    expect(polled).toBeLessThanOrEqual(PAYMENT_POLL_WINDOW_MS / PAYMENT_POLL_INTERVAL_MS + 2);
  });

  it.each([
    ['EXPIRED', 'Đơn hàng đã hết hạn'],
    ['CANCELLED', 'Đơn hàng đã hủy'],
  ] as const)(
    'đơn %s: nói rõ hàng đã nhả, tiền lỡ trừ được hoàn, mời về giỏ',
    async (status, title) => {
      stubOrder(status);
      renderWithQueryClient(<OrderConfirmation orderNumber={ORDER_NUMBER} />);

      expect(await screen.findByRole('heading', { level: 1, name: title })).toBeInTheDocument();
      expect(screen.getByText(/được hoàn tự động/)).toBeInTheDocument();
      expect(screen.getByRole('link', { name: 'Về giỏ hàng' })).toHaveAttribute('href', '/cart');
    },
  );

  it('không đọc được đơn (cookie hết hạn): vẫn hiện mã đơn', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => problem(404, 'ORDER_NOT_FOUND')),
    );
    renderWithQueryClient(<OrderConfirmation orderNumber={ORDER_NUMBER} />);

    expect(await screen.findByText(/Không hiển thị được chi tiết đơn/)).toBeInTheDocument();
    expect(screen.getByText(ORDER_NUMBER)).toBeInTheDocument();
  });
});

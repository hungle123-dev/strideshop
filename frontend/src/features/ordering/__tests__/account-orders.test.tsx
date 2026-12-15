import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { AccountOrder } from '../components/account-order';
import { OrderHistory } from '../components/order-history';
import type { OrderSummary } from '../lib/types';
import { ORDER_NUMBER, json, order, problem, spaces } from './order-fixtures';

let search = '';
vi.mock('next/navigation', () => ({ useSearchParams: () => new URLSearchParams(search) }));

const summary = (orderNumber: string, over: Partial<OrderSummary> = {}): OrderSummary => ({
  orderNumber,
  status: 'CONFIRMED_COD',
  paymentMethod: 'COD',
  placedAt: '2026-12-12T10:05:00Z',
  total: { amount: 900000, currency: 'VND' },
  productName: 'Evo Runner',
  imageUrl: '',
  totalQuantity: 3,
  ...over,
});

const pageOf = (content: OrderSummary[], totalElements: number, totalPages: number) =>
  Response.json({
    number: 1,
    size: 10,
    totalElements,
    totalPages,
    numberOfElements: content.length,
    content,
  });

function stubFetch(...responses: (() => Response)[]) {
  let call = 0;
  const fetch = vi.fn(async (_url: string, _init?: RequestInit) =>
    responses[Math.min(call++, responses.length - 1)](),
  );
  vi.stubGlobal('fetch', fetch);
  return fetch;
}

beforeEach(() => {
  search = '';
});
afterEach(() => vi.unstubAllGlobals());

describe('OrderHistory (WEB-13)', () => {
  it('mỗi đơn một dòng, bấm vào thì sang chi tiết; nhiều trang thì có phân trang', async () => {
    search = 'page=2';
    const fetch = stubFetch(() =>
      pageOf([summary('SS-2026-000002'), summary('SS-2026-000001', { status: 'SHIPPED' })], 12, 2),
    );
    renderWithQueryClient(<OrderHistory />);

    const [first, second] = await screen.findAllByRole('listitem');
    expect(within(first).getByRole('link')).toHaveAttribute(
      'href',
      '/account/orders/SS-2026-000002',
    );
    expect(spaces(first.textContent ?? '')).toContain('12/12/2026 17:05');
    expect(spaces(first.textContent ?? '')).toContain('3 sản phẩm');
    expect(spaces(first.textContent ?? '')).toContain('900.000 ₫');
    expect(second).toHaveTextContent('Đang giao hàng');
    expect(fetch.mock.calls[0][0]).toBe('/api/v1/orders?page=2');
    expect(screen.getByRole('link', { name: 'Trang 1' })).toHaveAttribute(
      'href',
      '/account/orders',
    );
  });

  it.each(['0', '-1', '1.5', 'abc', '1e999'])('?page=%s thì coi như trang đầu', async (raw) => {
    search = `page=${raw}`;
    const fetch = stubFetch(() => pageOf([summary('SS-2026-000002')], 1, 1));
    renderWithQueryClient(<OrderHistory />);

    await screen.findByRole('listitem');
    expect(fetch.mock.calls[0][0]).toBe('/api/v1/orders?page=1');
  });

  it('chưa có đơn nào thì mời mua sắm; trang quá cuối thì mời về trang đầu', async () => {
    stubFetch(() => pageOf([], 0, 0));
    const { unmount } = renderWithQueryClient(<OrderHistory />);
    expect(await screen.findByText('Bạn chưa có đơn hàng nào.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Bắt đầu mua sắm' })).toHaveAttribute('href', '/');
    unmount();

    search = 'page=99';
    stubFetch(() => pageOf([], 12, 2));
    renderWithQueryClient(<OrderHistory />);
    expect(await screen.findByRole('link', { name: 'Về trang đầu' })).toHaveAttribute(
      'href',
      '/account/orders',
    );
  });

  it('tải lỗi thì có nút thử lại', async () => {
    stubFetch(
      () => problem(503, 'UNAVAILABLE'),
      () => pageOf([summary('SS-2026-000002')], 1, 1),
    );
    renderWithQueryClient(<OrderHistory />);

    await userEvent.click(await screen.findByRole('button', { name: 'Thử lại' }));
    expect(await screen.findByText('SS-2026-000002')).toBeInTheDocument();
  });
});

describe('AccountOrder (WEB-13)', () => {
  it('đơn COD: lịch sử bắt đầu bằng "Đã đặt hàng", không hiện "Chờ thanh toán"', async () => {
    const fetch = stubFetch(() =>
      json({
        ...order('CONFIRMED_COD', 'COD'),
        statusHistory: [
          { status: 'PENDING_PAYMENT', at: '2026-12-12T10:00:00Z' },
          { status: 'CONFIRMED_COD', at: '2026-12-12T10:01:00Z' },
        ],
      }),
    );
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    const history = await screen.findByRole('region', { name: 'Lịch sử đơn hàng' });
    expect(
      within(history)
        .getAllByRole('listitem')
        .map((li) => spaces(li.textContent ?? '')),
    ).toEqual([
      'Đã đặt hàng12/12/2026 17:00',
      'Đã xác nhận, thanh toán khi nhận hàng12/12/2026 17:01',
    ]);
    expect(screen.queryByText('Chờ thanh toán')).not.toBeInTheDocument();
    expect(screen.getByText('1 Duong ABC, Phuong 1, Ha Noi')).toBeInTheDocument();
    expect(screen.getByText('Evo Runner')).toBeInTheDocument();
    expect(fetch.mock.calls[0][0]).toBe(`/api/v1/orders/${ORDER_NUMBER}`);
  });

  it('đơn thẻ chưa trả: có đường quay lại nhập thẻ', async () => {
    stubFetch(() => json(order('PENDING_PAYMENT')));
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    expect(await screen.findByRole('link', { name: 'Nhập thẻ để thanh toán' })).toHaveAttribute(
      'href',
      `/checkout/payment/${ORDER_NUMBER}`,
    );
  });

  it('đơn của người khác (404): nói không tìm thấy, không mời thử lại', async () => {
    stubFetch(() => problem(404, 'ORDER_NOT_FOUND'));
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    expect(await screen.findByText(/Không tìm thấy đơn hàng này/)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Thử lại' })).not.toBeInTheDocument();
  });

  it('backend lỗi: có nút thử lại, không nói là không tìm thấy', async () => {
    stubFetch(
      () => problem(503, 'UNAVAILABLE'),
      () => json(order('PAID')),
    );
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    const retry = await screen.findByRole('button', { name: 'Thử lại' });
    expect(screen.queryByText(/Không tìm thấy/)).not.toBeInTheDocument();
    await userEvent.click(retry);
    await waitFor(() => expect(screen.getByText('Đã thanh toán')).toBeInTheDocument());
  });
});

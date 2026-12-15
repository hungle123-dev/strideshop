import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { AccountOrder } from '../components/account-order';
import type { OrderDetail } from '../lib/types';
import { ORDER_NUMBER, json, order, problem } from './order-fixtures';

vi.mock('next/navigation', () => ({ useSearchParams: () => new URLSearchParams() }));

const cancelled = (base: OrderDetail, refundStatus: OrderDetail['refundStatus']): OrderDetail => ({
  ...base,
  status: 'CANCELLED',
  refundStatus,
});

/**
 * `GET` trả lần lượt từng đơn trong `views` (lần cuối lặp lại), `POST .../cancel` trả `onCancel`.
 * `onCancel` là promise thì request treo tới khi test cho nó trả lời.
 */
function stubApi(views: OrderDetail[], onCancel: () => Response | Promise<Response>) {
  let reads = 0;
  const fetch = vi.fn(async (_url: string, init?: RequestInit) =>
    init?.method === 'POST' ? onCancel() : json(views[Math.min(reads++, views.length - 1)]),
  );
  vi.stubGlobal('fetch', fetch);
  return fetch;
}

const posts = (fetch: ReturnType<typeof stubApi>) =>
  fetch.mock.calls.filter(([, init]) => init?.method === 'POST');

async function confirmCancel() {
  await userEvent.click(await screen.findByRole('button', { name: 'Hủy đơn hàng' }));
  const dialog = await screen.findByRole('alertdialog');
  await userEvent.click(within(dialog).getByRole('button', { name: 'Hủy đơn' }));
}

afterEach(() => vi.unstubAllGlobals());

describe('Hủy đơn (WEB-14)', () => {
  it('hỏi lại trước khi hủy; chọn "Giữ đơn" thì không gửi gì', async () => {
    const fetch = stubApi([order('CONFIRMED_COD', 'COD')], () => json({}));
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    await userEvent.click(await screen.findByRole('button', { name: 'Hủy đơn hàng' }));
    const dialog = await screen.findByRole('alertdialog', { name: 'Hủy đơn hàng này?' });
    expect(dialog).toHaveTextContent('Bạn chưa phải trả đồng nào cho đơn này.');
    expect(dialog).toHaveTextContent('Đơn đã hủy thì không khôi phục được.');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Giữ đơn' }));

    await waitFor(() => expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument());
    expect(posts(fetch)).toHaveLength(0);
  });

  it('đơn COD: hủy xong thì báo đã hủy, trạng thái đổi, hết nút hủy', async () => {
    const cod = order('CONFIRMED_COD', 'COD');
    const fetch = stubApi([cod], () => json(cancelled(cod, 'NONE')));
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    await confirmCancel();

    expect(await screen.findByRole('status')).toHaveTextContent('Đã hủy đơn hàng.');
    expect(screen.getByText('Đã hủy')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Hủy đơn hàng' })).not.toBeInTheDocument();
    expect(screen.queryByText('Hoàn tiền')).not.toBeInTheDocument();
    expect(posts(fetch)[0][0]).toBe(`/api/v1/orders/${ORDER_NUMBER}/cancel`);
  });

  it('đơn đã trả thẻ: nói trước là tiền được hoàn, hủy xong thì hiện "Đang hoàn tiền"', async () => {
    const paid = order('PAID');
    stubApi([paid], () => json(cancelled(paid, 'PENDING')));
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    await userEvent.click(await screen.findByRole('button', { name: 'Hủy đơn hàng' }));
    expect(await screen.findByRole('alertdialog')).toHaveTextContent(
      'Số tiền bạn đã trả sẽ được hoàn về thẻ.',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Hủy đơn' }));

    expect(await screen.findByText('Đang hoàn tiền')).toBeInTheDocument();
    expect(screen.getByText(/Cửa hàng đang hoàn tiền về thẻ của bạn/)).toBeInTheDocument();
  });

  it('đơn đã hoàn xong: hiện "Đã hoàn tiền", không còn câu đang hoàn', async () => {
    stubApi([cancelled(order('PAID'), 'REFUNDED')], () => json({}));
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    expect(await screen.findByText('Đã hoàn tiền')).toBeInTheDocument();
    expect(screen.queryByText(/đang hoàn tiền về thẻ/)).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Hủy đơn hàng' })).not.toBeInTheDocument();
  });

  it('đơn đang xử lý: không có nút hủy', async () => {
    stubApi([order('PROCESSING')], () => json({}));
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    expect(await screen.findByText('Đang chuẩn bị hàng')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Hủy đơn hàng' })).not.toBeInTheDocument();
  });

  it('nhân viên vừa xử lý đơn (409): tải lại đơn, nói rõ vì sao không hủy được nữa', async () => {
    const fetch = stubApi([order('PAID'), order('PROCESSING')], () =>
      problem(409, 'ORDER_INVALID_TRANSITION'),
    );
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    await confirmCancel();

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Đơn vừa chuyển sang "Đang chuẩn bị hàng" nên không hủy được nữa.',
    );
    expect(screen.queryByRole('button', { name: 'Hủy đơn hàng' })).not.toBeInTheDocument();
    expect(fetch.mock.calls.filter(([, init]) => init?.method !== 'POST')).toHaveLength(2);
  });

  it('tab khác vừa hủy (409): tải lại và báo đơn đã hủy, không báo lỗi', async () => {
    const paid = order('PAID');
    stubApi([paid, cancelled(paid, 'REFUNDED')], () => problem(409, 'ORDER_INVALID_TRANSITION'));
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    await confirmCancel();

    expect(await screen.findByText('Đã hủy đơn hàng.')).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(screen.getByText('Đã hoàn tiền')).toBeInTheDocument();
  });

  it('409 mà đơn vẫn hủy được (bị đổi cùng lúc): mời thử lại, nút vẫn còn', async () => {
    stubApi([order('CONFIRMED_COD', 'COD')], () => problem(409, 'CONCURRENT_MODIFICATION'));
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    await confirmCancel();

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Đơn vừa thay đổi trong lúc bạn hủy',
    );
    expect(screen.getByRole('button', { name: 'Hủy đơn hàng' })).toBeEnabled();
  });

  it('tiền của đơn thẻ còn chờ chưa rõ (503): mời thử lại sau, đơn không đổi', async () => {
    stubApi([order('PENDING_PAYMENT')], () => problem(503, 'PAYMENT_NOT_SETTLED'));
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    await confirmCancel();

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Cổng thanh toán chưa xác nhận khoản thanh toán',
    );
    expect(screen.getByText('Chờ thanh toán')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Hủy đơn hàng' })).toBeEnabled();
  });

  it('lỗi khác: báo chưa hủy được', async () => {
    stubApi([order('PAID')], () => problem(500, 'INTERNAL_ERROR'));
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    await confirmCancel();

    expect(await screen.findByRole('alert')).toHaveTextContent('Chưa hủy được đơn. Hãy thử lại.');
  });

  it('đang hủy thì nút bị khóa, không bấm hủy lần hai được', async () => {
    let answer: (response: Response) => void = () => {};
    const paid = order('PAID');
    const fetch = stubApi([paid], () => new Promise<Response>((resolve) => (answer = resolve)));
    renderWithQueryClient(<AccountOrder orderNumber={ORDER_NUMBER} />);

    await confirmCancel();

    expect(await screen.findByRole('button', { name: 'Đang hủy…' })).toBeDisabled();
    answer(json(cancelled(paid, 'REFUNDED')));
    expect(await screen.findByText('Đã hoàn tiền')).toBeInTheDocument();
    expect(posts(fetch)).toHaveLength(1);
  });
});

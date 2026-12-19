import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { OrderLookup } from '../components/order-lookup';
import { ORDER_NUMBER, json, order, problem } from './order-fixtures';

let search = '';
vi.mock('next/navigation', () => ({
  useSearchParams: () => new URLSearchParams(search),
  useRouter: () => ({ push: vi.fn() }),
}));

function stubFetch(response: () => Response) {
  const fetch = vi.fn(async (_url: string, _init?: RequestInit) => response());
  vi.stubGlobal('fetch', fetch);
  return fetch;
}

/** What the server sends back: phone, street, email already hidden (BD-15). */
const masked = () => {
  const found = order('SHIPPED', 'COD');
  return json({
    ...found,
    email: 'g***@example.com',
    shippingAddress: {
      ...found.shippingAddress,
      fullName: 'N. V. A',
      phone: '09******67',
      line1: '',
      ward: '',
    },
  });
};

beforeEach(() => {
  search = '';
});
afterEach(() => vi.unstubAllGlobals());

describe('OrderLookup (ORD-13)', () => {
  it('link từ email đã có mã đơn: chỉ cần gõ email, thấy đơn, không có nút thao tác', async () => {
    search = `number=${ORDER_NUMBER}`;
    const fetch = stubFetch(masked);
    renderWithQueryClient(<OrderLookup />);

    expect(screen.getByLabelText('Mã đơn hàng')).toHaveValue(ORDER_NUMBER);
    expect(screen.getByLabelText('Email lúc đặt hàng')).toHaveFocus();
    await userEvent.type(screen.getByLabelText('Email lúc đặt hàng'), 'guest@example.com');
    await userEvent.click(screen.getByRole('button', { name: 'Xem đơn hàng' }));

    expect(await screen.findByText('09******67', { exact: false })).toBeInTheDocument();
    expect(screen.getAllByText('Đang giao hàng').length).toBeGreaterThan(0);
    expect(screen.getByText(/được che bớt/)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Hủy đơn hàng' })).not.toBeInTheDocument();
    const [url, init] = fetch.mock.calls[0];
    expect(url).toBe('/api/v1/orders/lookup');
    expect(init?.method).toBe('POST');
    expect(JSON.parse(String(init?.body))).toEqual({
      orderNumber: ORDER_NUMBER,
      email: 'guest@example.com',
    });

    await userEvent.click(screen.getByRole('button', { name: 'Tra cứu đơn khác' }));
    expect(screen.getByLabelText('Mã đơn hàng')).toHaveValue('');
  });

  it('sai mã hoặc sai email: một câu, gợi ý xem lại email xác nhận; sửa ô thì câu đó mất', async () => {
    stubFetch(() => problem(404, 'ORDER_NOT_FOUND'));
    renderWithQueryClient(<OrderLookup />);

    await userEvent.type(screen.getByLabelText('Mã đơn hàng'), ORDER_NUMBER);
    await userEvent.type(screen.getByLabelText('Email lúc đặt hàng'), 'other@example.com');
    await userEvent.click(screen.getByRole('button', { name: 'Xem đơn hàng' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Không tìm thấy đơn với mã và email này',
    );
    await userEvent.type(screen.getByLabelText('Email lúc đặt hàng'), 'x');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('thử quá nhiều lần (429 từ nginx): bảo chờ một phút', async () => {
    stubFetch(() => problem(429, 'TOO_MANY_REQUESTS'));
    renderWithQueryClient(<OrderLookup />);

    await userEvent.type(screen.getByLabelText('Mã đơn hàng'), ORDER_NUMBER);
    await userEvent.type(screen.getByLabelText('Email lúc đặt hàng'), 'guest@example.com');
    await userEvent.click(screen.getByRole('button', { name: 'Xem đơn hàng' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('chờ một phút');
  });

  it('ô trống hay email sai dạng: báo ngay, không gọi server', async () => {
    const fetch = stubFetch(masked);
    renderWithQueryClient(<OrderLookup />);

    await userEvent.type(screen.getByLabelText('Email lúc đặt hàng'), 'guest');
    await userEvent.click(screen.getByRole('button', { name: 'Xem đơn hàng' }));

    expect(await screen.findByText('Vui lòng nhập mã đơn hàng.')).toBeInTheDocument();
    expect(screen.getByText(/Email chưa đúng/)).toBeInTheDocument();
    expect(fetch).not.toHaveBeenCalled();
  });
});

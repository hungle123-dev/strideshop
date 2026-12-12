import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { onlineManager } from '@tanstack/react-query';
import { toast } from 'sonner';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { usePlaceOrder } from '../hooks/use-checkout';
import type { PlaceOrderRequest } from '../lib/types';

const push = vi.fn();
vi.mock('next/navigation', () => ({ useRouter: () => ({ push }) }));
vi.mock('sonner', () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

const request: PlaceOrderRequest = {
  email: 'guest@example.com',
  shippingAddress: {
    fullName: 'Nguyen Van A',
    phone: '0901234567',
    line1: '1 Duong ABC',
    line2: '',
    ward: '',
    district: '',
    province: 'Ha Noi',
  },
  shippingMethod: 'STANDARD',
  paymentMethod: 'COD',
};

const placed = () =>
  Response.json(
    {
      data: {
        orderNumber: 'SS-2026-000123',
        status: 'CONFIRMED_COD',
        total: { amount: 930000, currency: 'VND' },
        reservationExpiresAt: null,
        payment: null,
      },
    },
    { status: 201 },
  );
const problem = (status: number, code: string, extra: object = {}) =>
  Response.json(
    { status, code, ...extra },
    { status, headers: { 'content-type': 'application/problem+json' } },
  );

/** Mỗi lần gọi lấy một câu trả lời kế tiếp; ghi lại header `Idempotency-Key` đã gửi. */
function stubOrders(...answers: (() => Response | Promise<never>)[]) {
  const keys: string[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn(async (_url: string, init: RequestInit) => {
      keys.push(new Headers(init.headers).get('Idempotency-Key') ?? '');
      const answer = answers.shift();
      if (!answer) throw new Error('unexpected call');
      return answer();
    }),
  );
  return keys;
}

const networkDown = () => Promise.reject(new TypeError('Failed to fetch'));

function PlaceButton() {
  const place = usePlaceOrder();
  return (
    <>
      <button onClick={() => place.mutate(request)}>Đặt hàng</button>
      <button onClick={() => place.mutate({ ...request, email: 'other@example.com' })}>
        Đặt với email khác
      </button>
    </>
  );
}

async function clickPlace() {
  await userEvent.click(screen.getByRole('button', { name: 'Đặt hàng' }));
}

describe('usePlaceOrder (Idempotency-Key, WEB-10)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    sessionStorage.clear();
  });
  afterEach(() => vi.unstubAllGlobals());

  it('mất mạng rồi bấm lại: gửi cùng một key, server trả lại đúng đơn cũ', async () => {
    const keys = stubOrders(networkDown, placed);
    renderWithQueryClient(<PlaceButton />);

    await clickPlace();
    await waitFor(() => expect(toast.error).toHaveBeenCalled());
    await clickPlace();

    await waitFor(() => expect(push).toHaveBeenCalledWith('/checkout/confirmation/SS-2026-000123'));
    expect(keys).toHaveLength(2);
    expect(keys[0]).toMatch(/^[0-9a-f-]{36}$/);
    expect(keys[1]).toBe(keys[0]);
  });

  it('trình duyệt báo offline: vẫn gửi và báo lỗi ngay, không treo; key được giữ', async () => {
    onlineManager.setOnline(false);
    try {
      const keys = stubOrders(networkDown);
      renderWithQueryClient(<PlaceButton />);

      await clickPlace();

      await waitFor(() => expect(toast.error).toHaveBeenCalled());
      expect(keys).toHaveLength(1);
      expect(JSON.parse(sessionStorage.getItem('strideshop.checkout.attempt') ?? '{}').key).toBe(
        keys[0],
      );
    } finally {
      onlineManager.setOnline(true);
    }
  });

  it('5xx và REQUEST_IN_PROGRESS cũng giữ key', async () => {
    const keys = stubOrders(
      () => problem(500, 'INTERNAL_ERROR'),
      () => problem(409, 'REQUEST_IN_PROGRESS'),
      placed,
    );
    renderWithQueryClient(<PlaceButton />);

    for (let i = 0; i < 3; i++) {
      await clickPlace();
      await waitFor(() => expect(keys).toHaveLength(i + 1));
    }

    expect(new Set(keys).size).toBe(1);
  });

  it('đặt xong thì lượt sau dùng key mới', async () => {
    const keys = stubOrders(placed, placed);
    renderWithQueryClient(<PlaceButton />);

    await clickPlace();
    await waitFor(() => expect(push).toHaveBeenCalledTimes(1));
    await clickPlace();
    await waitFor(() => expect(push).toHaveBeenCalledTimes(2));

    expect(keys[1]).not.toBe(keys[0]);
  });

  it('sửa thông tin (body khác) thì dùng key khác, không bị 422', async () => {
    const keys = stubOrders(networkDown, placed);
    renderWithQueryClient(<PlaceButton />);

    await clickPlace();
    await waitFor(() => expect(keys).toHaveLength(1));
    await userEvent.click(screen.getByRole('button', { name: 'Đặt với email khác' }));
    await waitFor(() => expect(keys).toHaveLength(2));

    expect(keys[1]).not.toBe(keys[0]);
  });

  it('thiếu hàng: bỏ lượt, đánh dấu dòng thiếu và về giỏ', async () => {
    const keys = stubOrders(
      () =>
        problem(409, 'INSUFFICIENT_STOCK', {
          shortages: [{ skuId: 'sku-1', requested: 2, available: 1 }],
        }),
      placed,
    );
    renderWithQueryClient(<PlaceButton />);

    await clickPlace();
    await waitFor(() => expect(push).toHaveBeenCalledWith('/cart'));
    expect(toast.error).toHaveBeenCalledWith(
      'Một số sản phẩm không đủ hàng. Hãy kiểm tra lại giỏ.',
    );
    expect(JSON.parse(sessionStorage.getItem('strideshop.cart.shortLines') ?? '[]')).toEqual([
      { skuId: 'sku-1', available: 1 },
    ]);

    await clickPlace();
    await waitFor(() => expect(keys).toHaveLength(2));
    expect(keys[1]).not.toBe(keys[0]); // server đã lưu 409 theo key cũ
  });
});

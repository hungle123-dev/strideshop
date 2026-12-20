import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { PurchasePanel, SoldOutLabel } from '../components/purchase-panel';
import type { ProductSize } from '../lib/types';

vi.mock('next/navigation', () => ({
  useRouter: () => ({ push: vi.fn() }),
  useSearchParams: () => new URLSearchParams(),
}));
vi.mock('sonner', () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

const sizes: ProductSize[] = [
  { skuId: 'a', label: '40', availability: 'IN_STOCK' },
  { skuId: 'b', label: '41', availability: 'OUT' },
];

const emptyCart = { lines: [], totalQuantity: 1, subtotal: null, maxQuantityPerLine: 5 };

function renderPurchase(fresh: ProductSize[] = sizes) {
  const fetchMock = vi.fn((url: string, _init?: RequestInit) =>
    Promise.resolve(
      url.includes('/cart')
        ? Response.json({ data: emptyCart })
        : Response.json({ data: { colorway: { sizes: fresh } } }),
    ),
  );
  vi.stubGlobal('fetch', fetchMock);
  renderWithQueryClient(
    <>
      <SoldOutLabel code="SX1" sizes={sizes} />
      <PurchasePanel code="SX1" sizes={sizes} />
    </>,
  );
  return () => fetchMock.mock.calls.filter(([url]) => url.includes('/cart/items'));
}

describe('PurchasePanel', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('cảnh báo theo tồn kho vừa tải thay cho dữ liệu trang đã cache', async () => {
    renderPurchase([{ ...sizes[0], availability: 'LOW' }, sizes[1]]);
    expect(await screen.findByText('Sắp hết hàng')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Thêm vào giỏ' })).toBeEnabled();
  });

  it('chưa chọn size thì không thêm vào giỏ và báo lỗi (FR-CART-02)', async () => {
    const cartCalls = renderPurchase();

    await userEvent.click(screen.getByRole('button', { name: 'Thêm vào giỏ' }));

    expect(cartCalls()).toHaveLength(0);
    expect(screen.getByRole('alert')).toHaveTextContent('Vui lòng chọn size');
  });

  it('chọn size rồi thêm vào giỏ: gửi đúng SKU', async () => {
    const cartCalls = renderPurchase();

    await userEvent.click(screen.getByRole('radio', { name: '40' }));
    await userEvent.click(screen.getByRole('button', { name: 'Thêm vào giỏ' }));

    await waitFor(() => expect(cartCalls()).toHaveLength(1));
    expect(JSON.parse(String(cartCalls()[0]?.[1]?.body))).toEqual({ skuId: 'a', quantity: 1 });
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('tồn kho tải lại ở client: size vừa hết hàng bị gạch', async () => {
    renderPurchase([
      { skuId: 'a', label: '40', availability: 'OUT' },
      { skuId: 'b', label: '41', availability: 'OUT' },
    ]);

    expect(await screen.findByRole('status')).toHaveTextContent('Hết hàng');
    expect(await screen.findByRole('button', { name: 'Hết hàng' })).toBeDisabled();
    expect(screen.getByRole('radio', { name: '40, hết hàng' })).toHaveAttribute(
      'aria-disabled',
      'true',
    );
  });
});

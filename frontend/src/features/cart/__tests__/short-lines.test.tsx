import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { CartContents } from '../components/cart-contents';
import { rememberShortLines } from '../lib/short-lines';

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock('sonner', () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

const vnd = (amount: number) => ({ amount, currency: 'VND' });
const cart = (quantity: number) => ({
  data: {
    lines: [
      {
        skuId: 'sku-1',
        quantity,
        available: true,
        productName: 'Evo Runner',
        productSlug: 'evo-runner',
        colorwayCode: 'EVO1',
        colorName: 'Midnight Black',
        sizeLabel: '42',
        imageUrl: null,
        unitPrice: vnd(900000),
        listPrice: vnd(900000),
        lineTotal: vnd(900000 * quantity),
      },
    ],
    totalQuantity: quantity,
    subtotal: vnd(900000 * quantity),
    maxQuantityPerLine: 5,
  },
});

describe('Giỏ sau khi đặt hàng báo thiếu (WEB-10)', () => {
  beforeEach(() => sessionStorage.clear());
  afterEach(() => vi.unstubAllGlobals());

  it('đánh dấu dòng thiếu, khóa thanh toán tới khi khách sửa dòng đó', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (_url: string, init?: RequestInit) =>
        Response.json(init?.method === 'PATCH' ? cart(1) : cart(2)),
      ),
    );
    rememberShortLines([{ skuId: 'sku-1', available: 1 }]);
    renderWithQueryClient(<CartContents />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Chỉ còn 1 sản phẩm, hãy giảm số lượng.',
    );
    expect(screen.getByRole('button', { name: 'Thanh toán' })).toBeDisabled();

    await userEvent.selectOptions(screen.getByLabelText('Số lượng'), '1');

    await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument());
    expect(screen.getByRole('link', { name: 'Thanh toán' })).toHaveAttribute('href', '/checkout');
  });

  it('hết hẳn hàng: mời xóa dòng', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json(cart(1))),
    );
    rememberShortLines([{ skuId: 'sku-1', available: 0 }]);
    renderWithQueryClient(<CartContents />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Sản phẩm này vừa hết hàng, hãy xóa khỏi giỏ.',
    );
  });
});

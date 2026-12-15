import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { CartContents } from '../components/cart-contents';

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock('sonner', () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

const vnd = (amount: number) => ({ amount, currency: 'VND' });
const cart = (quantity: number, stock: 'IN_STOCK' | 'SHORT' | 'OUT') => ({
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
        stock,
      },
    ],
    totalQuantity: quantity,
    subtotal: vnd(900000 * quantity),
    maxQuantityPerLine: 5,
  },
});

describe('Cảnh báo tồn kho ở giỏ (CART-03)', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('kho không đủ: đánh dấu dòng, khóa thanh toán tới khi số lượng vừa với kho', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (_url: string, init?: RequestInit) =>
        Response.json(init?.method === 'PATCH' ? cart(1, 'IN_STOCK') : cart(2, 'SHORT')),
      ),
    );
    renderWithQueryClient(<CartContents />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Không đủ hàng cho số lượng này, hãy giảm số lượng.',
    );
    expect(
      screen.getByText('Có sản phẩm không đủ hàng, hãy sửa trước khi thanh toán.'),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Thanh toán' })).toBeDisabled();

    await userEvent.selectOptions(screen.getByLabelText('Số lượng'), '1');

    await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument());
    expect(screen.getByRole('link', { name: 'Thanh toán' })).toHaveAttribute('href', '/checkout');
  });

  it('giảm rồi mà kho vẫn không đủ: vẫn khóa', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (_url: string, init?: RequestInit) =>
        Response.json(init?.method === 'PATCH' ? cart(2, 'SHORT') : cart(3, 'SHORT')),
      ),
    );
    renderWithQueryClient(<CartContents />);
    await screen.findByRole('alert');

    await userEvent.selectOptions(screen.getByLabelText('Số lượng'), '2');

    await waitFor(() => expect(screen.getByLabelText('Số lượng')).toHaveValue('2'));
    expect(screen.getByRole('alert')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Thanh toán' })).toBeDisabled();
  });

  it('hết hẳn hàng: mời xóa dòng', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json(cart(1, 'OUT'))),
    );
    renderWithQueryClient(<CartContents />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Sản phẩm này đã hết hàng, hãy xóa khỏi giỏ.',
    );
    expect(screen.getByRole('button', { name: 'Thanh toán' })).toBeDisabled();
  });

  it('kho đủ: không cảnh báo, cho thanh toán', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json(cart(2, 'IN_STOCK'))),
    );
    renderWithQueryClient(<CartContents />);

    expect(await screen.findByRole('link', { name: 'Thanh toán' })).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
});

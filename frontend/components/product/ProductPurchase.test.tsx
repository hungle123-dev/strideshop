import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { ProductSize } from '@/lib/api/types';
import { ProductPurchase } from './ProductPurchase';

const sizes: ProductSize[] = [
  { skuId: 'a', label: '40', availability: 'IN_STOCK' },
  { skuId: 'b', label: '41', availability: 'OUT' },
];

function renderPurchase(onAdd = vi.fn(), fresh: ProductSize[] = sizes) {
  vi.stubGlobal(
    'fetch',
    vi.fn().mockResolvedValue(Response.json({ data: { colorway: { sizes: fresh } } })),
  );
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={client}>
      <ProductPurchase code="SX1" sizes={sizes} onAdd={onAdd} />
    </QueryClientProvider>,
  );
  return onAdd;
}

describe('ProductPurchase', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('chưa chọn size thì không thêm vào giỏ và báo lỗi (FR-CART-02)', async () => {
    const onAdd = renderPurchase();

    await userEvent.click(screen.getByRole('button', { name: 'Thêm vào giỏ' }));

    expect(onAdd).not.toHaveBeenCalled();
    expect(screen.getByRole('alert')).toHaveTextContent('Vui lòng chọn size');
  });

  it('chọn size rồi thêm vào giỏ', async () => {
    const onAdd = renderPurchase();

    await userEvent.click(screen.getByRole('radio', { name: '40' }));
    await userEvent.click(screen.getByRole('button', { name: 'Thêm vào giỏ' }));

    expect(onAdd).toHaveBeenCalledWith('a');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('tồn kho tải lại ở client: size vừa hết hàng bị gạch', async () => {
    renderPurchase(vi.fn(), [
      { skuId: 'a', label: '40', availability: 'OUT' },
      { skuId: 'b', label: '41', availability: 'OUT' },
    ]);

    expect(await screen.findByRole('button', { name: 'Hết hàng' })).toBeDisabled();
    expect(screen.getByRole('radio', { name: '40, hết hàng' })).toHaveAttribute(
      'aria-disabled',
      'true',
    );
  });
});

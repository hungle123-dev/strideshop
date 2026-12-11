import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { toast } from 'sonner';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { MiniCart } from '@/components/layout/MiniCart';
import { ApiError } from '@/lib/api/client';
import { cartErrorMessage, useAddToCart } from './useCart';

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock('sonner', () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

function AddButton() {
  const add = useAddToCart();
  return <button onClick={() => add.mutate({ skuId: 'sku-1', quantity: 1 })}>Thêm</button>;
}

/** Trả lời theo URL; POST /cart/items chờ `release()` để kịp thấy số optimistic. */
function stubApi(addResponse: () => Response) {
  let release!: () => void;
  const gate = new Promise<void>((resolve) => (release = resolve));
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string) => {
      if (url.endsWith('/cart/count')) return Response.json({ data: { count: 2 } });
      await gate;
      return addResponse();
    }),
  );
  return release;
}

function renderCart() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={client}>
      <MiniCart />
      <AddButton />
    </QueryClientProvider>,
  );
}

const badge = () => screen.getByTestId('cart-count');

describe('useAddToCart (optimistic)', () => {
  beforeEach(() => vi.clearAllMocks());
  afterEach(() => vi.unstubAllGlobals());

  it('tăng số mini-cart ngay, rồi lấy số server trả về', async () => {
    const release = stubApi(() =>
      Response.json({ data: { lines: [], totalQuantity: 4, subtotal: null } }),
    );
    renderCart();
    await waitFor(() => expect(badge()).toHaveTextContent('2'));

    await userEvent.click(screen.getByRole('button', { name: 'Thêm' }));
    expect(badge()).toHaveTextContent('3'); // chưa có phản hồi server

    release();
    await waitFor(() => expect(badge()).toHaveTextContent('4'));
    expect(toast.success).toHaveBeenCalled();
    expect(screen.getByRole('link')).toHaveAccessibleName('Giỏ hàng, 4 sản phẩm');
  });

  it('API từ chối thì trả số về như cũ và báo lỗi (rollback)', async () => {
    const release = stubApi(() =>
      Response.json(
        { status: 409, code: 'CART_LINE_LIMIT_EXCEEDED' },
        { status: 409, headers: { 'content-type': 'application/problem+json' } },
      ),
    );
    renderCart();
    await waitFor(() => expect(badge()).toHaveTextContent('2'));

    await userEvent.click(screen.getByRole('button', { name: 'Thêm' }));
    expect(badge()).toHaveTextContent('3');

    release();
    await waitFor(() => expect(badge()).toHaveTextContent('2'));
    expect(toast.error).toHaveBeenCalledWith('Mỗi sản phẩm chỉ mua tối đa 5 cái.');
  });
});

describe('cartErrorMessage', () => {
  it('đổi mã lỗi API thành câu dễ hiểu, lỗi lạ dùng câu chung', () => {
    expect(cartErrorMessage(new ApiError({ status: 404, code: 'SKU_NOT_FOUND' }))).toBe(
      'Sản phẩm này không còn bán.',
    );
    expect(cartErrorMessage(new TypeError('Failed to fetch'))).toBe(
      'Không cập nhật được giỏ hàng, vui lòng thử lại.',
    );
  });
});

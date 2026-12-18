import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { toast } from 'sonner';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '@/shared/lib/api-client';
import { renderWithQueryClient } from '@tests/render';
import { MiniCart } from '../components/mini-cart';
import { useAddToCart } from '../hooks/use-cart';
import { cartErrorMessage } from '../lib/cart-errors';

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
  let count = 2;
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string) => {
      if (url.endsWith('/cart/count')) return Response.json({ data: { count } });
      await gate;
      const res = addResponse();
      if (res.ok) count = 4;
      return res;
    }),
  );
  return release;
}

function renderCart() {
  renderWithQueryClient(
    <>
      <MiniCart />
      <AddButton />
    </>,
  );
}

const badge = () => screen.getByTestId('cart-count');

describe('useAddToCart (optimistic)', () => {
  beforeEach(() => vi.clearAllMocks());
  afterEach(() => vi.unstubAllGlobals());

  it('tăng số mini-cart ngay, rồi lấy số server trả về', async () => {
    const release = stubApi(() =>
      Response.json({
        data: { lines: [], totalQuantity: 4, subtotal: null, maxQuantityPerLine: 5 },
      }),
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
    expect(toast.error).toHaveBeenCalledWith('Sản phẩm này đã đạt số lượng tối đa trong giỏ.');
  });
});

describe('useAddToCart: bấm liên tục (REV-07 T-4)', () => {
  beforeEach(() => vi.clearAllMocks());
  afterEach(() => vi.unstubAllGlobals());

  /** Mỗi POST chờ tới khi test trả lời nó; GET /cart/count trả số thật trên server. */
  function stubServer(initial: number) {
    const server = { count: initial };
    const posts: ((res: Response) => void)[] = [];
    vi.stubGlobal(
      'fetch',
      vi.fn((url: string) =>
        url.endsWith('/cart/count')
          ? Promise.resolve(Response.json({ data: { count: server.count } }))
          : new Promise<Response>((resolve) => posts.push(resolve)),
      ),
    );
    const added = (totalQuantity: number) =>
      Response.json({ data: { lines: [], totalQuantity, subtotal: null, maxQuantityPerLine: 5 } });
    const refused = () =>
      Response.json(
        { status: 409, code: 'OUT_OF_STOCK' },
        { status: 409, headers: { 'content-type': 'application/problem+json' } },
      );
    return { server, posts, added, refused };
  }

  async function clickTwice() {
    renderCart();
    await waitFor(() => expect(badge()).toHaveTextContent('1'));
    const button = screen.getByRole('button', { name: 'Thêm' });
    await userEvent.click(button);
    await userEvent.click(button);
  }

  /**
   * Lượt sau chỉ đi khi lượt trước đã có câu trả lời: response không thể về lẫn thứ tự, và lượt
   * đầu của khách vãng lai đã kịp nhận cookie giỏ, nên lượt sau không tạo giỏ thứ hai (TD-22).
   */
  it('lượt sau chờ lượt trước; số cuối là số server trả về sau cùng', async () => {
    const { server, posts, added } = stubServer(1);
    await clickTwice();

    expect(badge()).toHaveTextContent('3'); // cả hai lượt cộng ngay, chưa chờ server
    expect(posts).toHaveLength(1);

    server.count = 2;
    posts[0](added(2));
    await waitFor(() => expect(posts).toHaveLength(2));
    server.count = 3;
    posts[1](added(3));

    await waitFor(() => expect(toast.success).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(badge()).toHaveTextContent('3'));
  });

  it('lượt đầu bị từ chối: trả lại phần của nó, lượt sau vẫn chạy', async () => {
    const { server, posts, added, refused } = stubServer(1);
    await clickTwice();

    posts[0](refused());
    await waitFor(() => expect(toast.error).toHaveBeenCalledTimes(1));
    await waitFor(() => expect(posts).toHaveLength(2));
    server.count = 2;
    posts[1](added(2));

    await waitFor(() => expect(badge()).toHaveTextContent('2'));
  });
});

describe('cartErrorMessage', () => {
  it('đổi mã lỗi API thành câu dễ hiểu, lỗi lạ dùng câu chung', () => {
    expect(cartErrorMessage(new ApiError({ status: 404, code: 'SKU_NOT_FOUND' }))).toBe(
      'Sản phẩm này không còn bán.',
    );
    expect(cartErrorMessage(new ApiError({ status: 409, code: 'OUT_OF_STOCK' }))).toBe(
      'Size này vừa hết hàng, hãy chọn size khác.',
    );
    expect(cartErrorMessage(new TypeError('Failed to fetch'))).toBe(
      'Không cập nhật được giỏ hàng, vui lòng thử lại.',
    );
  });
});

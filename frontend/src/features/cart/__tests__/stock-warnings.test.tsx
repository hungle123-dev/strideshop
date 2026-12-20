import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { t } from '@/shared/i18n';
import * as session from '@/shared/lib/session';
import { CartContents } from '../components/cart-contents';

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock('sonner', () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

const vnd = (amount: number) => ({ amount, currency: 'VND' });
const cart = (quantity: number, stock: 'IN_STOCK' | 'SHORT' | 'OUT', maxQuantity = 5) => ({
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
        maxQuantity,
      },
    ],
    totalQuantity: quantity,
    subtotal: vnd(900000 * quantity),
    maxQuantityPerLine: 5,
  },
});

describe('Phí giao hàng ở giỏ (UX-01)', () => {
  afterEach(() => {
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it('trang chủ và trang sản phẩm dùng cùng ngưỡng, tách điều kiện của khách và thành viên', () => {
    const threshold = '1.800.000 ₫';
    const fee = '25.000 ₫';
    for (const message of [
      t.site.announcement(threshold),
      t.home.benefits.shipping.text(threshold),
      t.productDetail.shippingFee(fee, threshold),
    ]) {
      expect(message).toMatch(/Thành viên.*miễn phí.*Khách khác/);
      expect(message).toContain(threshold);
    }
    expect(t.productDetail.shippingFee(fee, threshold)).toContain(fee);
    expect(t.site.announcement(null)).toBe('Miễn phí giao hàng cho thành viên');
    expect(t.home.benefits.shipping.text(null)).toBe('Cho thành viên');
  });

  it('thành viên vẫn thấy miễn phí khi thiếu chính sách giao hàng', async () => {
    vi.spyOn(session, 'sessionState').mockReturnValue({
      status: 'signed-in',
      account: { id: 'an', email: 'an@example.com', role: 'CUSTOMER' },
    });
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json(cart(1, 'IN_STOCK'))),
    );
    renderWithQueryClient(<CartContents shipping={null} />);
    expect(await screen.findByText('Thành viên được miễn phí giao hàng')).toBeVisible();
    expect(screen.queryByText(/Phí vận chuyển tính ở bước/)).not.toBeInTheDocument();
  });

  it('khách chưa có chính sách thì chờ báo phí ở bước thanh toán', async () => {
    vi.spyOn(session, 'sessionState').mockReturnValue({ status: 'guest' });
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json(cart(1, 'IN_STOCK'))),
    );
    renderWithQueryClient(<CartContents shipping={null} />);
    expect(await screen.findByText(/Phí vận chuyển tính ở bước/)).toBeVisible();
  });

  it.each([1, 2, 3])('khách mua %i đôi, ngưỡng lấy từ chính sách', async (quantity) => {
    vi.spyOn(session, 'sessionState').mockReturnValue({ status: 'guest' });
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json(cart(quantity, 'IN_STOCK'))),
    );
    renderWithQueryClient(
      <CartContents shipping={{ flatFee: vnd(30000), freeThreshold: vnd(1800000) }} />,
    );
    if (quantity === 1) {
      expect(await screen.findByText(/Mua thêm 900.000/)).toBeVisible();
    } else {
      expect(await screen.findByText('Đơn này được miễn phí giao hàng')).toBeVisible();
    }
    expect(screen.queryByText(/Phí vận chuyển tính ở bước/)).not.toBeInTheDocument();
  });
});

describe('Cảnh báo tồn kho ở giỏ (CART-03)', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('kho không đủ: đánh dấu dòng, khóa thanh toán tới khi số lượng vừa với kho', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (_url: string, init?: RequestInit) =>
        Response.json(init?.method === 'PATCH' ? cart(1, 'IN_STOCK', 1) : cart(2, 'SHORT', 1)),
      ),
    );
    renderWithQueryClient(<CartContents shipping={null} />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Chỉ còn 1 đôi size này, hãy giảm số lượng.',
    );
    expect(
      screen.getByText('Có sản phẩm không đủ hàng, hãy sửa trước khi thanh toán.'),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Thanh toán' })).toBeDisabled();

    await userEvent.selectOptions(screen.getByLabelText('Số lượng'), '1');

    await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument());
    expect(screen.getByRole('link', { name: 'Thanh toán' })).toHaveAttribute('href', '/checkout');
  });

  /** REV-07 Q-4: khách thấy giới hạn trước khi chọn; số đang có vẫn hiện nhưng không chọn lại được. */
  it('ô số lượng chỉ cho chọn tới số còn bán', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json(cart(3, 'SHORT', 2))),
    );
    renderWithQueryClient(<CartContents shipping={null} />);
    await screen.findByRole('alert');

    const options = Array.from(
      (screen.getByLabelText('Số lượng') as HTMLSelectElement).options,
    ).map((o) => [o.value, o.disabled]);
    expect(options).toEqual([
      ['1', false],
      ['2', false],
      ['3', true],
    ]);
    expect(screen.getByRole('button', { name: 'Thanh toán' })).toBeDisabled();
  });

  it('hết hẳn hàng: mời xóa dòng', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json(cart(1, 'OUT', 0))),
    );
    renderWithQueryClient(<CartContents shipping={null} />);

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
    renderWithQueryClient(<CartContents shipping={null} />);

    expect(await screen.findByRole('link', { name: 'Thanh toán' })).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
});

/** REV-08 T1/T4: đơn chưa trả bị hủy (có khi lúc khách không xem), giỏ nói hàng đã về từ đơn nào. */
describe('Hàng của đơn chưa trả về lại giỏ (REV-08)', () => {
  afterEach(() => vi.unstubAllGlobals());

  const restoredCart = (capped: boolean) => {
    const body = cart(2, 'IN_STOCK');
    return { data: { ...body.data, restored: { orderNumber: 'SS-2026-000123', capped } } };
  };

  it('báo đơn nào đã về giỏ', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json(restoredCart(false))),
    );
    renderWithQueryClient(<CartContents shipping={null} />);

    const notice = await screen.findByRole('status');
    expect(notice).toHaveTextContent('Đơn SS-2026-000123 chưa được thanh toán nên đã hủy');
    expect(notice).not.toHaveTextContent('vượt quá');
  });

  it('có size bị cắt theo giới hạn mỗi dòng: nói rõ giữ lại bao nhiêu', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json(restoredCart(true))),
    );
    renderWithQueryClient(<CartContents shipping={null} />);

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Có size vượt quá 5 đôi nên chỉ giữ lại 5 đôi.',
    );
  });

  it('giỏ không có hàng vừa về: không hiện thông báo', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json(cart(2, 'IN_STOCK'))),
    );
    renderWithQueryClient(<CartContents shipping={null} />);

    await screen.findByText('Evo Runner');
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
  });
});

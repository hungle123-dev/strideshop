import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { CheckoutFlow } from '../components/checkout-flow';

const push = vi.fn();
const replace = vi.fn();
let search = new URLSearchParams();
vi.mock('next/navigation', () => ({
  useRouter: () => ({ push, replace }),
  usePathname: () => '/checkout',
  useSearchParams: () => search,
}));
vi.mock('sonner', () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

const vnd = (amount: number) => ({ amount, currency: 'VND' });
const quote = {
  lines: [
    {
      skuId: 'sku-1',
      productName: 'Evo Runner',
      colorName: 'Midnight Black',
      sizeLabel: '42',
      imageUrl: null,
      unitPrice: vnd(900000),
      quantity: 1,
      lineTotal: vnd(900000),
    },
  ],
  shippingMethod: 'STANDARD',
  subtotal: vnd(900000),
  discount: vnd(0),
  shippingFee: vnd(30000),
  total: vnd(930000),
};

function stubQuote(response: () => Response = () => Response.json({ data: quote })) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () => response()),
  );
}

describe('CheckoutFlow', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    search = new URLSearchParams();
  });
  afterEach(() => vi.unstubAllGlobals());

  it('hiện tóm tắt đơn do server tính', async () => {
    stubQuote();
    renderWithQueryClient(<CheckoutFlow />);

    expect(await screen.findByText('Evo Runner')).toBeInTheDocument();
    expect(
      screen.getByText('930.000 ₫', { normalizer: (s) => s.replace(/\s/g, ' ') }),
    ).toBeInTheDocument();
  });

  it('bước 1 trống: không đi tiếp, báo lỗi tiếng Việt cạnh từng ô', async () => {
    stubQuote();
    renderWithQueryClient(<CheckoutFlow />);

    await userEvent.click(screen.getByRole('button', { name: 'Tiếp tục' }));

    expect(await screen.findByLabelText('Email')).toHaveAccessibleDescription(
      /Vui lòng nhập thông tin này/,
    );
    expect(screen.getByLabelText('Số điện thoại')).toHaveAttribute('aria-invalid', 'true');
    expect(push).not.toHaveBeenCalled();
  });

  it('bước 1 hợp lệ: sang bước 2 qua ?step=2', async () => {
    stubQuote();
    renderWithQueryClient(<CheckoutFlow />);

    await userEvent.type(screen.getByLabelText('Email'), 'guest@example.com');
    await userEvent.type(screen.getByLabelText('Họ và tên'), 'Nguyen Van A');
    await userEvent.type(screen.getByLabelText('Số điện thoại'), '090 123 4567');
    await userEvent.type(screen.getByLabelText('Địa chỉ'), '1 Duong ABC');
    await userEvent.type(screen.getByLabelText('Tỉnh/Thành phố'), 'Ha Noi');
    await userEvent.click(screen.getByRole('button', { name: 'Tiếp tục' }));

    await waitFor(() => expect(push).toHaveBeenCalledWith('/checkout?step=2', { scroll: false }));
  });

  it('mở thẳng ?step=3 khi chưa qua bước 1: quay về bước 1', async () => {
    search = new URLSearchParams('step=3');
    stubQuote();
    renderWithQueryClient(<CheckoutFlow />);

    expect(screen.getByRole('heading', { name: /Thông tin giao hàng/ })).toBeInTheDocument();
    await waitFor(() => expect(replace).toHaveBeenCalledWith('/checkout', { scroll: false }));
  });

  it('giỏ trống: không cho thanh toán, mời về giỏ', async () => {
    stubQuote(() =>
      Response.json(
        { status: 409, code: 'CART_EMPTY' },
        { status: 409, headers: { 'content-type': 'application/problem+json' } },
      ),
    );
    renderWithQueryClient(<CheckoutFlow />);

    expect(
      await screen.findByText('Giỏ hàng đang trống, chưa thể thanh toán.'),
    ).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Về giỏ hàng' })).toHaveAttribute('href', '/cart');
  });
});

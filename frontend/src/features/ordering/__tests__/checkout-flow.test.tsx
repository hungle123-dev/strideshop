import { act, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClientProvider } from '@tanstack/react-query';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import * as session from '@/shared/lib/session';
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
  cartVersion: 7,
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
    sessionStorage.clear();
  });
  afterEach(() => vi.unstubAllGlobals());

  it('hiện tóm tắt đơn do server tính', async () => {
    stubQuote();
    renderWithQueryClient(<CheckoutFlow stripeKey={null} />);

    expect(await screen.findByText('Evo Runner')).toBeInTheDocument();
    expect(
      screen.getByText('930.000 ₫', { normalizer: (s) => s.replace(/\s/g, ' ') }),
    ).toBeInTheDocument();
  });

  it('bước 1 trống: không đi tiếp, báo lỗi tiếng Việt cạnh từng ô', async () => {
    stubQuote();
    renderWithQueryClient(<CheckoutFlow stripeKey={null} />);

    await userEvent.click(screen.getByRole('button', { name: 'Tiếp tục' }));

    expect(await screen.findByLabelText('Email')).toHaveAccessibleDescription(
      /Vui lòng nhập email/,
    );
    expect(screen.getByLabelText('Số điện thoại')).toHaveAttribute('aria-invalid', 'true');
    expect(push).not.toHaveBeenCalled();
  });

  it('bước 1 hợp lệ: sang bước 2 qua ?step=2', async () => {
    stubQuote();
    renderWithQueryClient(<CheckoutFlow stripeKey={null} />);

    await userEvent.type(screen.getByLabelText('Email'), 'guest@example.com');
    await userEvent.type(screen.getByLabelText('Họ và tên'), 'Nguyen Van A');
    await userEvent.type(screen.getByLabelText('Số điện thoại'), '090 123 4567');
    await userEvent.type(screen.getByLabelText('Địa chỉ'), '1 Duong ABC');
    await userEvent.type(screen.getByLabelText('Phường/Xã'), 'Phuong 1');
    await userEvent.type(screen.getByLabelText('Tỉnh/Thành phố'), 'Ha Noi');
    await userEvent.click(screen.getByRole('button', { name: 'Tiếp tục' }));

    await waitFor(() => expect(push).toHaveBeenCalledWith('/checkout?step=2', { scroll: false }));
  });

  it('mở thẳng ?step=2 khi chưa qua bước 1: quay về bước 1', async () => {
    search = new URLSearchParams('step=2');
    stubQuote();
    renderWithQueryClient(<CheckoutFlow stripeKey={null} />);

    expect(screen.getByRole('heading', { name: /Thông tin giao hàng/ })).toBeInTheDocument();
    await waitFor(() => expect(replace).toHaveBeenCalledWith('/checkout', { scroll: false }));
  });

  describe('email tài khoản (WEB-13)', () => {
    let state: session.SessionState;
    let listener = () => {};
    const become = (next: session.SessionState) =>
      act(() => {
        state = next;
        listener();
      });
    const signedIn = (name: string): session.SessionState => ({
      status: 'signed-in',
      account: { id: name, email: `${name}@example.com`, role: 'CUSTOMER' },
    });

    beforeEach(() => {
      state = { status: 'unknown' };
      vi.spyOn(session, 'sessionState').mockImplementation(() => state);
      vi.spyOn(session, 'subscribeSession').mockImplementation((l) => {
        listener = l;
        return () => {};
      });
      vi.spyOn(session, 'currentToken').mockResolvedValue(null);
      stubQuote();
    });
    afterEach(() => vi.restoreAllMocks());

    it('biết là ai rồi thì điền sẵn; đổi tài khoản thì đổi theo', () => {
      renderWithQueryClient(<CheckoutFlow stripeKey={null} />);
      expect(screen.getByLabelText('Email')).toHaveValue('');

      become(signedIn('an'));
      expect(screen.getByLabelText('Email')).toHaveValue('an@example.com');
      become(signedIn('binh'));
      expect(screen.getByLabelText('Email')).toHaveValue('binh@example.com');
    });

    it('khách đã tự gõ email khác thì giữ nguyên', async () => {
      renderWithQueryClient(<CheckoutFlow stripeKey={null} />);
      await userEvent.type(screen.getByLabelText('Email'), 'me@example.com');

      become(signedIn('an'));
      expect(screen.getByLabelText('Email')).toHaveValue('me@example.com');
    });
  });

  it('giá đổi lúc bấm Đặt hàng (BD-12): gửi tổng đang thấy, báo cạnh nút, tóm tắt hiện tổng mới', async () => {
    let total = 930000;
    const sent: unknown[] = [];
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string, init?: RequestInit) => {
        if (url.includes('/checkout/quote')) {
          return Response.json({ data: { ...quote, total: vnd(total) } });
        }
        sent.push(JSON.parse(String(init?.body)));
        total = 1030000; // giá vừa tăng trên server
        return Response.json(
          { status: 409, code: 'PRICE_CHANGED', expectedTotal: vnd(930000), total: vnd(1030000) },
          { status: 409, headers: { 'content-type': 'application/problem+json' } },
        );
      }),
    );
    const { client, rerender } = renderWithQueryClient(<CheckoutFlow stripeKey={null} />);
    const goTo = (step: number) => {
      search = new URLSearchParams(`step=${step}`);
      rerender(
        <QueryClientProvider client={client}>
          <CheckoutFlow stripeKey={null} />
        </QueryClientProvider>,
      );
    };
    const money = (text: string) =>
      screen.findByText(text, { normalizer: (s) => s.replace(/\s/g, ' ') });

    await userEvent.type(screen.getByLabelText('Email'), 'guest@example.com');
    await userEvent.type(screen.getByLabelText('Họ và tên'), 'Nguyen Van A');
    await userEvent.type(screen.getByLabelText('Số điện thoại'), '090 123 4567');
    await userEvent.type(screen.getByLabelText('Địa chỉ'), '1 Duong ABC');
    await userEvent.type(screen.getByLabelText('Phường/Xã'), 'Phuong 1');
    await userEvent.type(screen.getByLabelText('Tỉnh/Thành phố'), 'Ha Noi');
    await userEvent.click(screen.getByRole('button', { name: 'Tiếp tục' }));
    await waitFor(() => expect(push).toHaveBeenCalledTimes(1));
    goTo(2);
    await money('930.000 ₫');
    await userEvent.click(screen.getByRole('button', { name: 'Đặt hàng' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      /Tổng tiền đã đổi từ 930.000 ₫ thành 1.030.000 ₫/,
    );
    // REV-07 U-1: cùng phiên bản giỏ khách đang nhìn
    expect(sent).toEqual([
      expect.objectContaining({ expectedTotal: vnd(930000), expectedCartVersion: 7 }),
    ]);
    expect(await money('1.030.000 ₫')).toBeInTheDocument();
    expect(push).toHaveBeenCalledTimes(1); // vẫn ở bước thanh toán
  });

  /** REV-07 U-1: tab khác đổi size cùng giá; server từ chối, trang nói rõ và tải lại tóm tắt. */
  it('giỏ đổi ở tab khác lúc bấm Đặt hàng: báo cạnh nút, ở lại, tóm tắt tải lại', async () => {
    let quotes = 0;
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) => {
        if (url.includes('/checkout/quote')) {
          quotes++;
          return Response.json({ data: { ...quote, cartVersion: 7 + quotes } });
        }
        return Response.json(
          { status: 409, code: 'CART_CHANGED' },
          { status: 409, headers: { 'content-type': 'application/problem+json' } },
        );
      }),
    );
    search = new URLSearchParams('step=2');
    sessionStorage.setItem(
      'strideshop.checkout.draft',
      JSON.stringify({
        values: {
          email: 'guest@example.com',
          fullName: 'Nguyen Van A',
          phone: '0901234567',
          line1: '1 Duong ABC',
          line2: '',
          ward: 'Phuong 1',
          district: '',
          province: 'Ha Noi',
          shippingMethod: 'STANDARD',
          paymentMethod: 'COD',
        },
        unlocked: 2,
      }),
    );
    renderWithQueryClient(<CheckoutFlow stripeKey={null} />);

    await userEvent.click(await screen.findByRole('button', { name: 'Đặt hàng' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/Giỏ hàng vừa thay đổi/);
    await waitFor(() => expect(quotes).toBeGreaterThan(1));
    expect(push).not.toHaveBeenCalled();
  });

  /** REV-07 Q-3, U-4: tải lại trang không mất những gì đã gõ, và về đúng bước đã tới. */
  it('tải lại trang: các ô và bước đã tới còn nguyên', async () => {
    stubQuote();
    const first = renderWithQueryClient(<CheckoutFlow stripeKey={null} />);
    await userEvent.type(screen.getByLabelText('Họ và tên'), 'Nguyen Van A');
    first.unmount();

    renderWithQueryClient(<CheckoutFlow stripeKey={null} />);

    await waitFor(() => expect(screen.getByLabelText('Họ và tên')).toHaveValue('Nguyen Van A'));
  });

  /** REV-07 U-2: đặt xong bấm Back: giỏ đã trống vì hàng rời giỏ cùng lúc với đơn. */
  it('vừa đặt đơn rồi quay lại: chỉ tới đơn vừa đặt', async () => {
    sessionStorage.setItem('strideshop.checkout.placed', 'SS-2026-000123');
    stubQuote(() =>
      Response.json(
        { status: 409, code: 'CART_EMPTY' },
        { status: 409, headers: { 'content-type': 'application/problem+json' } },
      ),
    );
    renderWithQueryClient(<CheckoutFlow stripeKey={null} />);

    expect(await screen.findByText(/Bạn vừa đặt đơn SS-2026-000123/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Xem đơn vừa đặt' })).toHaveAttribute(
      'href',
      '/checkout/confirmation/SS-2026-000123',
    );
  });

  it('giỏ trống: không cho thanh toán, mời về giỏ', async () => {
    stubQuote(() =>
      Response.json(
        { status: 409, code: 'CART_EMPTY' },
        { status: 409, headers: { 'content-type': 'application/problem+json' } },
      ),
    );
    renderWithQueryClient(<CheckoutFlow stripeKey={null} />);

    expect(
      await screen.findByText('Giỏ hàng đang trống, chưa thể thanh toán.'),
    ).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Về giỏ hàng' })).toHaveAttribute('href', '/cart');
  });

  /** REV-08 T5: báo giá kiểm tồn kho, thiếu hàng thì nói ngay ở bước đầu chứ không đợi bấm Đặt hàng. */
  it('giỏ có món không đủ hàng: nói ngay, mời về giỏ sửa', async () => {
    stubQuote(() =>
      Response.json(
        { status: 409, code: 'INSUFFICIENT_STOCK' },
        { status: 409, headers: { 'content-type': 'application/problem+json' } },
      ),
    );
    renderWithQueryClient(<CheckoutFlow stripeKey={null} />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Một số sản phẩm không đủ hàng. Hãy kiểm tra lại giỏ.',
    );
    expect(screen.getByRole('link', { name: 'Về giỏ hàng' })).toHaveAttribute('href', '/cart');
    expect(screen.queryByRole('button', { name: 'Tiếp tục' })).not.toBeInTheDocument();
  });
});

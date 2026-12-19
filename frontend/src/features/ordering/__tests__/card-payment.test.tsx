import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { CardPayment } from '../components/card-payment';
import { rememberPlacedOrder } from '../lib/checkout-draft';
import { ORDER_NUMBER, json, order, problem, spaces } from './order-fixtures';

const push = vi.fn();
const replace = vi.fn();
vi.mock('next/navigation', () => ({ useRouter: () => ({ push, replace }) }));

// Stripe giả ở ranh giới thư viện: Payment Element là iframe của Stripe, test không nhập thẻ thật.
const { confirmPayment } = vi.hoisted(() => ({ confirmPayment: vi.fn() }));
vi.mock('@stripe/stripe-js', () => ({ loadStripe: vi.fn(async () => ({})) }));
vi.mock('@stripe/react-stripe-js', () => ({
  Elements: ({
    children,
    options,
  }: {
    children: React.ReactNode;
    options: { clientSecret: string };
  }) => <div data-client-secret={options.clientSecret}>{children}</div>,
  PaymentElement: () => <div>Ô nhập thẻ</div>,
  useStripe: () => ({ confirmPayment }),
  useElements: () => ({}),
}));

const stripeAttempt = () => json({ provider: 'STRIPE', clientSecret: 'pi_1_secret_abc' });

/** Đơn đọc bằng GET, PaymentIntent bằng POST …/payment: mỗi lần POST lấy câu trả lời kế tiếp. */
function stubApi(payment: (() => Response)[], detail = () => json(order('PENDING_PAYMENT'))) {
  const calls: string[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string, init: RequestInit = {}) => {
      if (url.endsWith('/payment')) {
        calls.push(init.method ?? 'GET');
        const answer = payment.shift();
        if (!answer) throw new Error('unexpected payment call');
        return answer();
      }
      return detail();
    }),
  );
  return calls;
}

const payButton = () => screen.findByRole('button', { name: /Thanh toán/ });

describe('CardPayment (bước nhập thẻ, WEB-11)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('mở Payment Element bằng clientSecret của đơn, nút ghi đúng số tiền', async () => {
    const calls = stubApi([stripeAttempt]);
    renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey="pk_test_123" />);

    expect(await screen.findByText('Ô nhập thẻ')).toBeInTheDocument();
    expect(screen.getByText('Ô nhập thẻ').closest('[data-client-secret]')).toHaveAttribute(
      'data-client-secret',
      'pi_1_secret_abc',
    );
    await waitFor(async () =>
      expect(spaces((await payButton()).textContent ?? '')).toBe('Thanh toán 930.000 ₫'),
    );
    expect(calls).toEqual(['POST']);
  });

  it('trả xong: sang trang xác nhận, return_url là địa chỉ tuyệt đối của trang đó', async () => {
    stubApi([stripeAttempt]);
    confirmPayment.mockResolvedValue({ paymentIntent: { status: 'succeeded' } });
    renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey="pk_test_123" />);

    await userEvent.click(await payButton());

    await waitFor(() => expect(push).toHaveBeenCalledWith('/checkout/confirmation/SS-2026-000123'));
    expect(confirmPayment).toHaveBeenCalledWith(
      expect.objectContaining({
        redirect: 'if_required',
        confirmParams: {
          return_url: `${window.location.origin}/checkout/confirmation/SS-2026-000123`,
        },
      }),
    );
  });

  it('thẻ bị từ chối: ở lại trang, hiện lời của Stripe, bấm lại được (BD-14)', async () => {
    stubApi([stripeAttempt]);
    confirmPayment.mockResolvedValueOnce({
      error: { type: 'card_error', code: 'card_declined', message: 'Thẻ của bạn bị từ chối.' },
    });
    renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey="pk_test_123" />);

    await userEvent.click(await payButton());

    expect(await screen.findByRole('alert')).toHaveTextContent('Thẻ của bạn bị từ chối.');
    expect(push).not.toHaveBeenCalled();
    expect(await payButton()).toBeEnabled();
  });

  it('lỗi không phải lỗi thẻ: câu chung, không lộ lời kỹ thuật', async () => {
    stubApi([stripeAttempt]);
    confirmPayment.mockResolvedValueOnce({
      error: { type: 'api_connection_error', message: 'Failed to fetch' },
    });
    renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey="pk_test_123" />);

    await userEvent.click(await payButton());

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Chưa thanh toán được. Vui lòng thử lại',
    );
  });

  it('PaymentIntent đã bị hủy (quá 15 phút): sang trang xác nhận để thấy trạng thái thật', async () => {
    stubApi([stripeAttempt]);
    confirmPayment.mockResolvedValueOnce({
      error: { type: 'invalid_request_error', code: 'payment_intent_unexpected_state' },
    });
    renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey="pk_test_123" />);

    await userEvent.click(await payButton());

    await waitFor(() => expect(push).toHaveBeenCalledWith('/checkout/confirmation/SS-2026-000123'));
  });

  it('cổng lỗi (503): báo và cho thử lại, lần sau mở được form', async () => {
    const calls = stubApi([() => problem(503, 'PAYMENT_PROVIDER_UNAVAILABLE'), stripeAttempt]);
    renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey="pk_test_123" />);

    expect(await screen.findByRole('alert')).toHaveTextContent('Cổng thanh toán chưa trả lời');
    await userEvent.click(screen.getByRole('button', { name: 'Thử lại' }));

    expect(await screen.findByText('Ô nhập thẻ')).toBeInTheDocument();
    expect(calls).toHaveLength(2);
  });

  it.each(['ORDER_NOT_PAYABLE', 'PAYMENT_CLOSED'])(
    'đơn không còn nhận thẻ (%s): chuyển sang trang xác nhận',
    async (code) => {
      stubApi([() => problem(409, code)]);
      renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey="pk_test_123" />);

      await waitFor(() =>
        expect(replace).toHaveBeenCalledWith('/checkout/confirmation/SS-2026-000123'),
      );
    },
  );

  it('đơn đã trả (mở lại trang sau khi trả): chuyển sang trang xác nhận', async () => {
    stubApi([stripeAttempt], () => json(order('PAID')));
    renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey="pk_test_123" />);

    await waitFor(() =>
      expect(replace).toHaveBeenCalledWith('/checkout/confirmation/SS-2026-000123'),
    );
  });

  it('không có quyền xem đơn (cookie hết hạn, trình duyệt khác): nói đơn tự hủy, hàng về giỏ', async () => {
    stubApi([() => problem(404, 'ORDER_NOT_FOUND')], () => problem(404, 'ORDER_NOT_FOUND'));
    renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey="pk_test_123" />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Không mở được đơn này để thanh toán',
    );
    expect(screen.getByRole('alert')).toHaveTextContent('hàng về lại giỏ');
    expect(screen.queryByRole('button', { name: 'Đổi cách thanh toán' })).not.toBeInTheDocument();
  });

  it('thiếu publishable key: báo chưa cấu hình, không gọi tạo PaymentIntent', async () => {
    const calls = stubApi([]);
    renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey={null} />);

    expect(await screen.findByRole('alert')).toHaveTextContent('chưa được cấu hình');
    expect(calls).toHaveLength(0);
  });

  it('backend dùng cổng giả (FAKE): báo chưa cấu hình thay vì mở Stripe với secret giả', async () => {
    stubApi([() => json({ provider: 'FAKE', clientSecret: 'pi_fake_x_secret_fake' })]);
    renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey="pk_test_123" />);

    expect(await screen.findByRole('alert')).toHaveTextContent('chưa được cấu hình');
    expect(screen.queryByText('Ô nhập thẻ')).not.toBeInTheDocument();
  });
});

/** REV-08 T6: tab vừa đặt đơn biết hạn giữ hàng, đếm ngược cho khách thấy. */
describe('CardPayment: đếm ngược hạn trả', () => {
  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
    sessionStorage.clear();
  });

  it('hiện thời gian còn lại theo hạn lưu lúc đặt đơn', async () => {
    const payBefore = new Date(Date.now() + 5 * 60_000 + 30_000).toISOString();
    rememberPlacedOrder(ORDER_NUMBER, payBefore);
    stubApi([stripeAttempt]);
    renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey="pk_test_123" />);

    expect(await screen.findByRole('timer')).toHaveTextContent(/Còn 5:(29|30) để thanh toán/);
  });

  it('đã quá hạn: báo hết thời gian giữ hàng', async () => {
    rememberPlacedOrder(ORDER_NUMBER, new Date(Date.now() - 1000).toISOString());
    stubApi([stripeAttempt]);
    renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey="pk_test_123" />);

    expect(await screen.findByRole('timer')).toHaveTextContent('Đã hết thời gian giữ hàng');
  });

  it('mở từ nơi khác (không biết hạn): không hiện đồng hồ', async () => {
    stubApi([stripeAttempt]);
    renderWithQueryClient(<CardPayment orderNumber={ORDER_NUMBER} stripeKey="pk_test_123" />);

    await screen.findByText('Ô nhập thẻ');
    expect(screen.queryByRole('timer')).not.toBeInTheDocument();
  });
});

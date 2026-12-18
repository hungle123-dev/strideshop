import { toast } from 'sonner';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { mergeGuestCart } from '../lib/merge-cart';

vi.mock('sonner', () => ({ toast: { info: vi.fn(), error: vi.fn() } }));

const line = (skuId: string, productName: string | null, sizeLabel: string | null) => ({
  skuId,
  productName,
  sizeLabel,
  quantity: 5,
});
const merged = (cappedSkuIds: string[] = []) =>
  Response.json({
    data: {
      cart: {
        maxQuantityPerLine: 5,
        lines: [
          line('a', 'Aero Runner', '42'),
          line('b', 'Swift Glide', '40'),
          line('c', null, null),
        ],
      },
      cappedSkuIds,
    },
  });
const problem = (status: number) => Response.json({ status, code: 'X' }, { status });

const fetchMock = vi.fn<typeof fetch>();

beforeEach(() => {
  vi.clearAllMocks();
  fetchMock.mockReset();
  localStorage.clear();
  vi.stubGlobal('fetch', fetchMock);
});
afterEach(() => vi.unstubAllGlobals());

describe('mergeGuestCart (CART-05)', () => {
  it('gửi đúng một request kèm token, không báo gì khi mọi thứ vừa giới hạn', async () => {
    fetchMock.mockResolvedValue(merged());

    await mergeGuestCart('token-cua-lan');

    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/v1/cart/merge');
    expect(init?.method).toBe('POST');
    expect(new Headers(init?.headers).get('Authorization')).toBe('Bearer token-cua-lan');
    expect(toast.info).not.toHaveBeenCalled();
    expect(toast.error).not.toHaveBeenCalled();
  });

  it('bị cắt số lượng: nói rõ sản phẩm nào, size nào', async () => {
    fetchMock.mockResolvedValue(merged(['a', 'c']));

    await mergeGuestCart('t');

    expect(toast.info).toHaveBeenCalledWith(
      'Giỏ hàng nhận tối đa 5 sản phẩm mỗi size',
      expect.objectContaining({ description: 'Aero Runner (size 42), Sản phẩm không còn bán' }),
    );
  });

  it.each([
    ['mất mạng', () => Promise.reject(new TypeError('Failed to fetch'))],
    ['server lỗi', () => Promise.resolve(problem(503))],
  ])('%s: gửi lại một lần, được thì khách không hay biết', async (_name, fail) => {
    fetchMock.mockImplementationOnce(fail).mockResolvedValueOnce(merged());

    await mergeGuestCart('t');

    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(toast.error).not.toHaveBeenCalled();
  });

  it('hỏng hẳn: báo cho khách, không ném lỗi để vẫn đăng nhập được', async () => {
    fetchMock.mockRejectedValue(new TypeError('Failed to fetch'));

    await expect(mergeGuestCart('t')).resolves.toBeUndefined();

    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(toast.error).toHaveBeenCalledTimes(1);
  });

  it('4xx: gửi lại cũng vậy nên không gửi lại', async () => {
    fetchMock.mockResolvedValue(problem(409));

    await mergeGuestCart('t');

    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(toast.error).toHaveBeenCalledTimes(1);
  });

  it.each([
    ['gộp được', () => Promise.resolve(merged())],
    ['không rõ kết quả', () => Promise.reject(new TypeError('Failed to fetch'))],
  ])('%s: báo các tab khác đọc lại giỏ (REV-07, U-3)', async (_name, answer) => {
    fetchMock.mockImplementation(answer);
    const heard = vi.fn();
    const other = new BroadcastChannel('strideshop.cart');
    other.onmessage = heard;

    await mergeGuestCart('t');

    await vi.waitFor(() => expect(heard).toHaveBeenCalled());
    other.close();
  });
});

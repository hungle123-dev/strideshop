import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { toast } from 'sonner';
import { renderWithQueryClient } from '@tests/render';
import * as session from '@/shared/lib/session';
import { WishlistButton, WishlistLink, WishlistProvider } from '../components/wishlist';
import {
  guestWishlist,
  mergeGuestWishlist,
  storeGuestWishlist,
  WISHLIST_KEY,
} from '../lib/guest-wishlist';

vi.mock('sonner', () => ({ toast: { error: vi.fn() } }));
const fetchMock = vi.fn<typeof fetch>();
const guest: session.SessionState = { status: 'guest' };
const member: session.SessionState = {
  status: 'signed-in',
  account: { id: 'an', email: 'an@example.com', role: 'CUSTOMER' },
};

beforeEach(() => {
  localStorage.clear();
  fetchMock.mockReset();
  vi.stubGlobal('fetch', fetchMock);
  vi.spyOn(session, 'sessionState').mockReturnValue(guest);
  vi.spyOn(session, 'accountId').mockImplementation((s = session.sessionState()) =>
    s.status === 'signed-in' ? s.account.id : null,
  );
});
afterEach(() => {
  localStorage.clear();
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

async function mount() {
  renderWithQueryClient(
    <WishlistProvider>
      <WishlistLink />
      <WishlistButton name="Aero" code="AERO1" />
      <WishlistButton name="Aero" code="AERO2" />
    </WishlistProvider>,
  );
  const heart = screen.getByRole('button', { name: /AERO1/ });
  await waitFor(() => expect(heart).toBeEnabled());
  return heart;
}

describe('WISH-01', () => {
  it('khách lưu theo phối màu, bấm hai lần trở lại trạng thái cũ', async () => {
    const heart = await mount();
    await userEvent.dblClick(heart);
    expect(guestWishlist()).toEqual([]);
    await userEvent.click(heart);
    expect(guestWishlist()).toEqual(['AERO1']);
    expect(heart).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByRole('button', { name: /AERO2/ })).toHaveAttribute('aria-pressed', 'false');
    expect(screen.getByRole('link')).toHaveAccessibleName('Yêu thích, 1 sản phẩm');
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('bỏ mã hỏng, không trùng và đọc được sau khi localStorage bị hỏng', () => {
    localStorage.setItem(WISHLIST_KEY, 'broken');
    expect(guestWishlist()).toEqual([]);
    localStorage.setItem(
      WISHLIST_KEY,
      JSON.stringify(['AERO1', 'AERO1', 123, null, '../bad', 'AERO2']),
    );
    expect(guestWishlist()).toEqual(['AERO1', 'AERO2']);
  });

  it('gộp đúng token, giữ mục thêm ở tab khác khi đang gộp', async () => {
    storeGuestWishlist(['AERO1', 'AERO2']);
    fetchMock.mockImplementationOnce(async () => {
      storeGuestWishlist(['AERO3', 'AERO1', 'AERO2']);
      return new Response(null, { status: 204 });
    });
    await mergeGuestWishlist('new-token');
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/v1/me/wishlist/merge',
      expect.objectContaining({
        method: 'POST',
        body: JSON.stringify({ colorwayCodes: ['AERO1', 'AERO2'] }),
      }),
    );
    expect(new Headers(fetchMock.mock.calls[0][1]?.headers).get('Authorization')).toBe(
      'Bearer new-token',
    );
    expect(guestWishlist()).toEqual(['AERO3']);
  });

  it('gộp theo lô, lỗi chỉ giữ lại lô chưa xong, gọi lại an toàn', async () => {
    storeGuestWishlist(Array.from({ length: 101 }, (_, i) => 'AERO' + i));
    fetchMock
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
      .mockRejectedValueOnce(new TypeError('offline'));
    await mergeGuestWishlist('token');
    expect(guestWishlist()).toEqual(['AERO0']);
    expect(toast.error).toHaveBeenCalled();
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }));
    await mergeGuestWishlist('token');
    await mergeGuestWishlist('token');
    expect(guestWishlist()).toEqual([]);
    expect(fetchMock).toHaveBeenCalledTimes(3);
  });

  it('thành viên bấm hai lần khi PUT chưa xong, DELETE chờ PUT và không ghi localStorage', async () => {
    vi.mocked(session.sessionState).mockReturnValue(member);
    vi.spyOn(session, 'currentToken').mockResolvedValue('token');
    let finish!: () => void;
    const pending = new Promise<Response>((resolve) => {
      finish = () => resolve(new Response(null, { status: 204 }));
    });
    const empty = () => Response.json({ data: { colorwayCodes: [] } });
    fetchMock
      .mockResolvedValueOnce(empty())
      .mockReturnValueOnce(pending)
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
      .mockResolvedValueOnce(empty());
    const heart = await mount();
    await userEvent.dblClick(heart);
    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(fetchMock.mock.calls[1][1]?.method).toBe('PUT');
    expect(heart).toHaveAttribute('aria-pressed', 'false');
    finish();
    await waitFor(() => expect(fetchMock).toHaveBeenCalledTimes(4));
    expect(fetchMock.mock.calls[2][1]?.method).toBe('DELETE');
    expect(guestWishlist()).toEqual([]);
  });
  it('mất mạng khi lưu và tải lại vẫn giữ trạng thái đã xác nhận', async () => {
    vi.mocked(session.sessionState).mockReturnValue(member);
    vi.spyOn(session, 'currentToken').mockResolvedValue('token');
    fetchMock
      .mockResolvedValueOnce(Response.json({ data: { colorwayCodes: ['AERO1'] } }))
      .mockRejectedValue(new TypeError('offline'));
    const heart = await mount();
    await userEvent.click(heart);
    await waitFor(() => expect(fetchMock).toHaveBeenCalledTimes(3));
    await waitFor(() => expect(heart).toHaveAttribute('aria-pressed', 'true'));
  });

  it('server từ chối thì bỏ trạng thái tạm và đọc lại danh sách', async () => {
    vi.mocked(session.sessionState).mockReturnValue(member);
    vi.spyOn(session, 'currentToken').mockResolvedValue('token');
    const empty = () => Response.json({ data: { colorwayCodes: [] } });
    fetchMock
      .mockResolvedValueOnce(empty())
      .mockResolvedValueOnce(new Response(null, { status: 404 }))
      .mockResolvedValueOnce(empty());
    const heart = await mount();
    await userEvent.click(heart);
    await waitFor(() => expect(fetchMock).toHaveBeenCalledTimes(3));
    await waitFor(() => expect(heart).toHaveAttribute('aria-pressed', 'false'));
  });
});

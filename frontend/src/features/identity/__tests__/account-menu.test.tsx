import { useQuery } from '@tanstack/react-query';
import { act, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { toast } from 'sonner';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { reloadAt } from '@/shared/lib/browser';
import * as session from '@/shared/lib/session';
import { renderWithQueryClient } from '@tests/render';
import { AccountMenu } from '../components/account-menu';
import { SessionWatcher } from '../components/session-watcher';

let path = '/categories/men-shoes';
let search = 'size=42';
vi.mock('next/navigation', () => ({
  usePathname: () => path,
  useSearchParams: () => new URLSearchParams(search),
}));
vi.mock('sonner', () => ({ toast: { error: vi.fn() } }));
vi.mock('@/shared/lib/browser', () => ({ reloadAt: vi.fn(), reload: vi.fn() }));

const signedIn = (id: string): session.SessionState => ({
  status: 'signed-in',
  account: { id, email: `${id}@example.com`, role: 'CUSTOMER' },
});
let state: session.SessionState;
const listeners = new Set<() => void>();
const become = (next: session.SessionState) =>
  act(() => {
    state = next;
    listeners.forEach((listener) => listener());
  });

beforeEach(() => {
  vi.clearAllMocks();
  path = '/categories/men-shoes';
  search = 'size=42';
  state = { status: 'unknown' };
  vi.spyOn(session, 'sessionState').mockImplementation(() => state);
  vi.spyOn(session, 'subscribeSession').mockImplementation((listener) => {
    listeners.add(listener);
    return () => listeners.delete(listener);
  });
  vi.spyOn(session, 'currentToken').mockResolvedValue(null);
});

describe('AccountMenu', () => {
  it('chưa biết là ai thì chưa hiện gì; khách thì có link nhớ trang đang xem', () => {
    renderWithQueryClient(<AccountMenu />);
    expect(screen.queryByRole('link')).not.toBeInTheDocument();

    become({ status: 'guest' });
    expect(screen.getByRole('link', { name: 'Đăng nhập' })).toHaveAttribute(
      'href',
      '/login?next=%2Fcategories%2Fmen-shoes%3Fsize%3D42',
    );
  });

  it('đang ở trang đăng ký thì giữ nguyên next cũ', () => {
    path = '/register';
    search = 'next=%2Fcart';
    state = { status: 'guest' };
    renderWithQueryClient(<AccountMenu />);
    expect(screen.getByRole('link')).toHaveAttribute('href', '/login?next=%2Fcart');
  });

  it('đăng xuất xong thì tải lại cả trang', async () => {
    vi.spyOn(session, 'signOut').mockResolvedValue();
    state = signedIn('an');
    renderWithQueryClient(<AccountMenu />);

    await userEvent.click(screen.getByRole('button', { name: 'Tài khoản' }));
    expect(screen.getByText('an@example.com')).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: 'Đơn hàng của tôi' })).toHaveAttribute(
      'href',
      '/account/orders',
    );
    await userEvent.click(screen.getByRole('menuitem', { name: 'Đăng xuất' }));

    await waitFor(() => expect(reloadAt).toHaveBeenCalledWith('/'));
  });

  it('đăng xuất lỗi thì nói rõ là chưa đăng xuất', async () => {
    vi.spyOn(session, 'signOut').mockRejectedValue(new TypeError('Failed to fetch'));
    state = signedIn('an');
    renderWithQueryClient(<AccountMenu />);

    await userEvent.click(screen.getByRole('button', { name: 'Tài khoản' }));
    await userEvent.click(screen.getByRole('menuitem', { name: 'Đăng xuất' }));

    await waitFor(() =>
      expect(toast.error).toHaveBeenCalledWith(expect.stringContaining('vẫn đang đăng nhập')),
    );
    expect(reloadAt).not.toHaveBeenCalled();
  });
});

describe('SessionWatcher', () => {
  it('đổi người thì xóa dữ liệu người trước và tải lại; chỉ mới biết là ai thì không', async () => {
    const load = vi.fn(async () => `đơn của ${session.accountId(state) ?? 'khách'}`);
    function Orders() {
      const { data } = useQuery({ queryKey: ['orders'], queryFn: load });
      return <p>{data ?? 'trống'}</p>;
    }
    const { client } = renderWithQueryClient(
      <>
        <SessionWatcher />
        <Orders />
      </>,
    );
    client.setQueryData(['order', 'cũ'], 'địa chỉ của An'); // trang đã rời đi
    await waitFor(() => expect(load).toHaveBeenCalledTimes(1));

    become(signedIn('an'));
    expect(load).toHaveBeenCalledTimes(1);

    become(signedIn('binh'));
    expect(client.getQueryData(['order', 'cũ'])).toBeUndefined();
    expect(await screen.findByText('đơn của binh')).toBeInTheDocument();

    become({ status: 'guest' });
    expect(await screen.findByText('đơn của khách')).toBeInTheDocument();
  });
});

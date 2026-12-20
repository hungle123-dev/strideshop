import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { NextRequest } from 'next/server';
import { unstable_doesMiddlewareMatch as doesProxyMatch } from 'next/experimental/testing/server';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as session from '@/shared/lib/session';
import { config, proxy } from '@/proxy';
import { renderWithQueryClient } from '@tests/render';
import { AccountMenu } from '../components/account-menu';
import { AdminGate, StaffGate } from '../components/staff-gate';
import { StaffNav } from '../components/staff-nav';

const replace = vi.fn();
const router = { replace };
vi.mock('next/navigation', () => ({
  useRouter: () => router,
  usePathname: () => '/admin/orders',
  useSearchParams: () => new URLSearchParams(),
}));

const signedIn = (role: session.Account['role']): session.SessionState => ({
  status: 'signed-in',
  account: { id: 'a1', email: 'a1@example.com', role },
});

const given = (state: session.SessionState) =>
  vi.spyOn(session, 'sessionState').mockReturnValue(state);

beforeEach(() => {
  vi.clearAllMocks();
  vi.spyOn(session, 'subscribeSession').mockReturnValue(() => {});
  vi.spyOn(session, 'currentToken').mockResolvedValue(null);
  window.history.replaceState(null, '', '/admin/orders?status=PAID');
});

describe('StaffGate (WEB-16)', () => {
  it.each(['STAFF', 'ADMIN'] as const)('%s vào được', (role) => {
    given(signedIn(role));
    renderWithQueryClient(<StaffGate>mọi đơn hàng</StaffGate>);
    expect(screen.getByText('mọi đơn hàng')).toBeInTheDocument();
  });

  it('khách hàng thì bị chặn, có đường về cửa hàng', () => {
    given(signedIn('CUSTOMER'));
    renderWithQueryClient(<StaffGate>mọi đơn hàng</StaffGate>);
    expect(screen.queryByText('mọi đơn hàng')).not.toBeInTheDocument();
    expect(screen.getByText(/không có quyền/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Về cửa hàng' })).toHaveAttribute('href', '/');
  });

  it('chưa đăng nhập thì sang đăng nhập, nhớ bộ lọc đang xem', () => {
    given({ status: 'guest' });
    renderWithQueryClient(<StaffGate>mọi đơn hàng</StaffGate>);
    expect(replace).toHaveBeenCalledWith('/login?next=%2Fadmin%2Forders%3Fstatus%3DPAID');
  });
});

describe('Phần sản phẩm chỉ cho ADMIN (WEB-15)', () => {
  const view = () =>
    renderWithQueryClient(
      <>
        <StaffNav />
        <AdminGate>bảng sản phẩm</AdminGate>
      </>,
    );

  it('ADMIN thấy link và vào được', () => {
    given(signedIn('ADMIN'));
    view();
    expect(screen.getByText('bảng sản phẩm')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Quản lý sản phẩm' })).toHaveAttribute(
      'href',
      '/admin/products',
    );
  });

  it('STAFF không thấy link, gõ thẳng URL thì bị chặn', () => {
    given(signedIn('STAFF'));
    view();
    expect(screen.queryByText('bảng sản phẩm')).not.toBeInTheDocument();
    expect(screen.getByText(/Chỉ quản trị viên/)).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Quản lý sản phẩm' })).not.toBeInTheDocument();
  });
});

describe('Menu tài khoản', () => {
  it.each([
    ['STAFF', true],
    ['CUSTOMER', false],
  ] as const)('%s: có link quản lý đơn hàng = %s', async (role, shown) => {
    given(signedIn(role));
    renderWithQueryClient(<AccountMenu />);
    await userEvent.click(screen.getByRole('button', { name: 'Tài khoản' }));
    await screen.findByRole('menuitem', { name: 'Đăng xuất' });
    expect(screen.queryByRole('menuitem', { name: 'Quản lý đơn hàng' }) !== null).toBe(shown);
  });
});

describe('proxy chặn /admin', () => {
  it('áp cho trang cần đăng nhập và URL sản phẩm, danh mục', () => {
    const matches = (url: string) => doesProxyMatch({ config, nextConfig: {}, url });
    expect(matches('/admin/orders')).toBe(true);
    expect(matches('/account/orders')).toBe(true);
    expect(matches('/categories/men')).toBe(true);
    expect(matches('/products/aero/AERO1')).toBe(true);
    expect(matches('/search')).toBe(false);
  });

  it('không có cookie thì sang đăng nhập', async () => {
    const response = await proxy(new NextRequest('http://shop.test/admin/orders?status=PAID'));
    expect(response.headers.get('location')).toBe(
      'http://shop.test/login?next=%2Fadmin%2Forders%3Fstatus%3DPAID',
    );
  });
});

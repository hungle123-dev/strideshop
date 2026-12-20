import { act, render, screen } from '@testing-library/react';
import { NextRequest } from 'next/server';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as session from '@/shared/lib/session';
import { proxy } from '@/proxy';
import { AccountGate } from '../components/account-gate';

const replace = vi.fn();
const router = { replace };
vi.mock('next/navigation', () => ({ useRouter: () => router }));

let state: session.SessionState;
const listeners = new Set<() => void>();

beforeEach(() => {
  vi.clearAllMocks();
  state = { status: 'unknown' };
  vi.spyOn(session, 'sessionState').mockImplementation(() => state);
  vi.spyOn(session, 'subscribeSession').mockImplementation((listener) => {
    listeners.add(listener);
    return () => listeners.delete(listener);
  });
  window.history.replaceState(null, '', '/account/orders?page=2');
});

describe('AccountGate', () => {
  it('chưa biết là ai thì vẫn vẽ trang; hết phiên thì ẩn và đưa về đăng nhập, nhớ chỗ đang xem', () => {
    render(<AccountGate>đơn của An</AccountGate>);
    expect(screen.getByText('đơn của An')).toBeInTheDocument();
    expect(replace).not.toHaveBeenCalled();

    act(() => {
      state = { status: 'guest' };
      listeners.forEach((listener) => listener());
    });
    expect(screen.queryByText('đơn của An')).not.toBeInTheDocument();
    expect(replace).toHaveBeenCalledWith('/login?next=%2Faccount%2Forders%3Fpage%3D2');
  });
});

describe('proxy', () => {
  const visit = (cookie?: string) =>
    proxy(
      new NextRequest('http://shop.test/account/orders?page=2', {
        headers: cookie ? { cookie } : {},
      }),
    );

  it('không có cookie signed_in thì sang đăng nhập, có thì cho qua', async () => {
    const blocked = await visit('cart_id=abc');
    expect(blocked.status).toBe(307);
    expect(blocked.headers.get('location')).toBe(
      'http://shop.test/login?next=%2Faccount%2Forders%3Fpage%3D2',
    );
    expect((await visit('signed_in=1')).headers.get('location')).toBeNull();
  });
});

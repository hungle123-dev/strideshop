import { beforeEach, describe, expect, it } from 'vitest';
import { ApiError } from '@/shared/lib/api-client';
import { cartRevision, markCartChanged, mayHaveChangedCart } from '../lib/cart-revision';

describe('cart-revision (REV-03)', () => {
  beforeEach(() => localStorage.clear());

  it('giữ nguyên tới khi khách sửa giỏ, mỗi lần sửa một mã mới', () => {
    expect(cartRevision()).toBe('');

    markCartChanged();
    const first = cartRevision();
    expect(cartRevision()).toBe(first);

    markCartChanged();
    expect(cartRevision()).not.toBe(first);
  });

  it('server từ chối (4xx) thì giỏ chưa đổi; mất mạng hoặc 5xx thì coi như đã đổi', () => {
    expect(mayHaveChangedCart(new ApiError({ status: 409 }))).toBe(false);
    expect(mayHaveChangedCart(new ApiError({ status: 500 }))).toBe(true);
    expect(mayHaveChangedCart(new TypeError('Failed to fetch'))).toBe(true);
  });
});

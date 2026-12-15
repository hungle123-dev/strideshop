import { afterEach, describe, expect, it, vi } from 'vitest';
import { stripePublishableKey } from '../lib/stripe-key.server';

describe('stripePublishableKey (đọc lúc chạy, M5 plan D-2)', () => {
  afterEach(() => vi.unstubAllEnvs());

  it('đọc STRIPE_PUBLISHABLE_KEY, bỏ khoảng trắng thừa', () => {
    vi.stubEnv('STRIPE_PUBLISHABLE_KEY', ' pk_test_123 ');
    expect(stripePublishableKey()).toBe('pk_test_123');
  });

  it('trống hoặc chỉ có khoảng trắng: coi như chưa cấu hình', () => {
    vi.stubEnv('STRIPE_PUBLISHABLE_KEY', ' ');
    expect(stripePublishableKey()).toBeNull();
    vi.stubEnv('STRIPE_PUBLISHABLE_KEY', '');
    expect(stripePublishableKey()).toBeNull();
  });

  it('không đọc biến NEXT_PUBLIC_ cũ: biến đó bị ghi cứng lúc build', () => {
    vi.stubEnv('STRIPE_PUBLISHABLE_KEY', '');
    vi.stubEnv('NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY', 'pk_test_old');
    expect(stripePublishableKey()).toBeNull();
  });
});

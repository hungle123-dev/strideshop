import { beforeEach, describe, expect, it } from 'vitest';

import { attemptKey, fingerprint, forgetAttempt } from '../lib/idempotency-key';

const body = JSON.stringify({
  email: 'guest@example.com',
  phone: '0900000000',
  province: 'Ha Noi',
});

describe('idempotency-key', () => {
  beforeEach(() => sessionStorage.clear());

  it('cùng body → cùng key; body khác → key mới', () => {
    const first = attemptKey(body, 'cart-1');

    expect(attemptKey(body, 'cart-1')).toBe(first);
    expect(attemptKey(body.replace('Ha Noi', 'Hue'), 'cart-1')).not.toBe(first);
  });

  it('cùng body nhưng giỏ đã đổi → key mới (REV-03)', () => {
    const first = attemptKey(body, 'cart-1');

    expect(attemptKey(body, 'cart-2')).not.toBe(first);
  });

  it('chỉ lưu dấu vân tay, không lưu thông tin cá nhân của khách', () => {
    attemptKey(body, 'cart-1');

    const stored = sessionStorage.getItem('strideshop.checkout.attempt') ?? '';
    expect(stored).not.toContain('guest@example.com');
    expect(stored).not.toContain('0900000000');
    expect(JSON.parse(stored).fingerprint).toBe(fingerprint(`cart-1\n${body}`));
  });

  it('forgetAttempt → lượt sau là key mới', () => {
    const first = attemptKey(body, 'cart-1');
    forgetAttempt();

    expect(attemptKey(body, 'cart-1')).not.toBe(first);
  });

  it('fingerprint ổn định và phân biệt được thay đổi nhỏ', () => {
    expect(fingerprint('abc')).toBe(fingerprint('abc'));
    expect(fingerprint('abc')).not.toBe(fingerprint('abd'));
  });
});

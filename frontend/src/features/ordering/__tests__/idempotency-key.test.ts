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
    const first = attemptKey(body);

    expect(attemptKey(body)).toBe(first);
    expect(attemptKey(body.replace('Ha Noi', 'Hue'))).not.toBe(first);
  });

  it('giỏ đổi thì body đổi (expectedCartVersion, REV-07) → key mới', () => {
    const first = attemptKey(JSON.stringify({ expectedCartVersion: 1 }));

    expect(attemptKey(JSON.stringify({ expectedCartVersion: 2 }))).not.toBe(first);
  });

  it('chỉ lưu dấu vân tay, không lưu thông tin cá nhân của khách', () => {
    attemptKey(body);

    const stored = sessionStorage.getItem('strideshop.checkout.attempt') ?? '';
    expect(stored).not.toContain('guest@example.com');
    expect(stored).not.toContain('0900000000');
    expect(JSON.parse(stored).fingerprint).toBe(fingerprint(body));
  });

  it('forgetAttempt → lượt sau là key mới', () => {
    const first = attemptKey(body);
    forgetAttempt();

    expect(attemptKey(body)).not.toBe(first);
  });

  it('fingerprint ổn định và phân biệt được thay đổi nhỏ', () => {
    expect(fingerprint('abc')).toBe(fingerprint('abc'));
    expect(fingerprint('abc')).not.toBe(fingerprint('abd'));
  });
});

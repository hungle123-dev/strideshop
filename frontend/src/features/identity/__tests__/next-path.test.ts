import { describe, expect, it } from 'vitest';
import { authLink, safeNext } from '../lib/next-path';

describe('safeNext', () => {
  it.each(['/cart', '/categories/men-shoes?size=42&color=black', '/products/a/B1#size'])(
    'giữ đường dẫn trong shop: %s',
    (next) => expect(safeNext(next)).toBe(next),
  );

  it.each([
    null,
    '',
    'cart',
    'https://evil.com',
    'javascript:alert(1)',
    '//evil.com',
    '/\\evil.com',
    '/\t/evil.com',
    '/.//evil.com',
    '/a/..//evil.com',
    ' /cart',
    '/login',
    '/login?next=/cart',
    '/register',
  ])('về trang chủ: %j', (next) => expect(safeNext(next)).toBe('/'));

  it('kết quả luôn cùng tên miền khi trình duyệt mở', () => {
    for (const raw of ['/.//evil.com', '/\\/evil.com', '/%2f/evil.com', '/@evil.com']) {
      expect(new URL(safeNext(raw), 'https://shop.example').host).toBe('shop.example');
    }
  });
});

describe('authLink', () => {
  it('nhớ chỗ đang đứng, trang chủ thì không cần', () => {
    expect(authLink('/login', '/c?size=42&p=2')).toBe('/login?next=%2Fc%3Fsize%3D42%26p%3D2');
    expect(authLink('/register', '/')).toBe('/register');
  });
});

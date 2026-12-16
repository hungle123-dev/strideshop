import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { refreshShop } from '../api/refresh-shop.server';

const revalidateTag = vi.hoisted(() => vi.fn());
vi.mock('next/cache', () => ({ revalidateTag, cacheLife: vi.fn(), cacheTag: vi.fn() }));

const call = (body: unknown) =>
  refreshShop(
    new Request('http://shop/admin/products/p1/refresh-shop', {
      method: 'POST',
      body: JSON.stringify(body),
    }),
    'p1',
  );
const backend = (status: number, body: unknown) => {
  const fetch = vi.fn<(url: string, init: RequestInit) => Promise<Response>>(async () =>
    Response.json(body, { status }),
  );
  vi.stubGlobal('fetch', fetch);
  return fetch;
};

beforeEach(() => {
  revalidateTag.mockClear();
  // hàm này chạy ở server Next
  vi.stubGlobal('window', undefined);
});
afterEach(() => vi.unstubAllGlobals());

describe('Làm mới cửa hàng sau khi admin lưu (WEB-15, D-9)', () => {
  it('bỏ cache mọi màu của sản phẩm và các danh sách, hết hạn ngay', async () => {
    const fetch = backend(200, { data: { colorways: [{ code: 'AAAA1' }, { code: 'BBBB2' }] } });
    expect((await call({ accessToken: 'a.b-c_d' })).status).toBe(204);
    expect(revalidateTag.mock.calls).toEqual([
      ['product:AAAA1', { expire: 0 }],
      ['product:BBBB2', { expire: 0 }],
      ['product-lists', { expire: 0 }],
    ]);
    const [url, init] = fetch.mock.calls[0];
    expect(url).toMatch(/\/api\/v1\/admin\/products\/p1$/);
    expect(new Headers(init.headers).get('Authorization')).toBe('Bearer a.b-c_d');
  });

  it('backend không nhận token thì không xóa gì', async () => {
    backend(403, { code: 'FORBIDDEN' });
    expect((await call({ accessToken: 'staff' })).status).toBe(403);
    expect(revalidateTag).not.toHaveBeenCalled();
  });

  it.each([null, {}, { accessToken: null }, { accessToken: 'a\r\nX: 1' }])(
    'body %j: 401, không hỏi backend',
    async (body) => {
      const fetch = backend(200, {});
      expect((await call(body)).status).toBe(401);
      expect(fetch).not.toHaveBeenCalled();
    },
  );
});

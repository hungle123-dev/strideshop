import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, apiData, apiFetch } from '../api-client';

function mockFetch(response: Response) {
  const fn = vi.fn().mockResolvedValue(response);
  vi.stubGlobal('fetch', fn);
  return fn;
}

describe('apiFetch', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('gọi cùng domain trên trình duyệt và bóc data', async () => {
    const fetchMock = mockFetch(Response.json({ data: [1, 2] }));

    await expect(apiData<number[]>('/categories/tree')).resolves.toEqual([1, 2]);
    expect(fetchMock.mock.calls[0][0]).toBe('/api/v1/categories/tree');
  });

  it('đổi problem+json thành ApiError giữ code', async () => {
    mockFetch(
      new Response(
        JSON.stringify({ status: 404, code: 'PRODUCT_NOT_FOUND', detail: 'Không có KK0000' }),
        { status: 404, headers: { 'content-type': 'application/problem+json' } },
      ),
    );

    const error = await apiFetch('/products/KK0000').catch((e: unknown) => e);
    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({
      status: 404,
      code: 'PRODUCT_NOT_FOUND',
      message: 'Không có KK0000',
    });
  });

  it('lỗi không có thân JSON vẫn thành ApiError', async () => {
    mockFetch(new Response('Bad Gateway', { status: 502, statusText: 'Bad Gateway' }));

    await expect(apiFetch('/x')).rejects.toMatchObject({ status: 502, code: 'UNKNOWN' });
  });

  it('gửi body thì đặt Content-Type JSON, 204 trả undefined', async () => {
    const fetchMock = mockFetch(new Response(null, { status: 204 }));

    await expect(apiFetch('/cart/items', { method: 'POST', body: '{}' })).resolves.toBeUndefined();
    const headers = fetchMock.mock.calls[0][1].headers as Headers;
    expect(headers.get('Content-Type')).toBe('application/json');
  });

  it('2xx không có thân (202) cũng trả undefined', async () => {
    mockFetch(new Response(null, { status: 202 }));

    await expect(apiFetch('/auth/password/forgot', { method: 'POST' })).resolves.toBeUndefined();
  });
});

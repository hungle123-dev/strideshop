import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { fetchProductImage } from '../lib/product-image.server';

const FILE = '0b9f1c9e-6f0a-4d7e-9a43-5a1f3a3f2b10.webp';

describe('fetchProductImage', () => {
  const fetchMock = vi.fn<typeof fetch>();

  beforeEach(() => {
    vi.stubGlobal('fetch', fetchMock);
    vi.stubEnv('IMAGE_ORIGIN_URL', 'https://images.example/');
  });
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.unstubAllEnvs();
    fetchMock.mockReset();
  });

  it('lấy file từ kho và cho cache vĩnh viễn', async () => {
    fetchMock.mockResolvedValue(
      new Response('bytes', { headers: { 'Content-Type': 'text/html' } }),
    );

    const response = await fetchProductImage(FILE);

    expect(fetchMock.mock.calls[0][0]).toBe(`https://images.example/products/${FILE}`);
    expect(response.status).toBe(200);
    expect(await response.text()).toBe('bytes');
    // theo tên file, không theo điều kho trả về
    expect(response.headers.get('Content-Type')).toBe('image/webp');
    expect(response.headers.get('X-Content-Type-Options')).toBe('nosniff');
    expect(response.headers.get('Cache-Control')).toContain('immutable');
  });

  it.each(['shoe.webp', '../secret.png', `${FILE}?x=1`, FILE.replace('webp', 'svg'), ''])(
    'không hỏi kho với tên lạ: %s',
    async (name) => {
      expect((await fetchProductImage(name)).status).toBe(404);
      expect(fetchMock).not.toHaveBeenCalled();
    },
  );

  it.each([
    [404, 404],
    [403, 502],
    [500, 502],
  ])('kho trả %i thì trả %i và không cache', async (stored, expected) => {
    fetchMock.mockResolvedValue(new Response(null, { status: stored }));

    const response = await fetchProductImage(FILE);

    expect(response.status).toBe(expected);
    expect(response.headers.get('Cache-Control')).toBe('no-store');
  });

  it('kho không trả lời thì 502', async () => {
    fetchMock.mockRejectedValue(new TypeError('fetch failed'));

    expect((await fetchProductImage(FILE)).status).toBe(502);
  });
});

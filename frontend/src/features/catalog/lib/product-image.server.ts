import { imageOriginUrl } from '@/shared/lib/site';

const CONTENT_TYPES: Record<string, string> = {
  jpg: 'image/jpeg',
  png: 'image/png',
  webp: 'image/webp',
};
const FILE_NAME = /^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}\.(jpg|png|webp)$/;

/**
 * Một ảnh sản phẩm lấy từ kho ảnh (ADM-02). Kho đọc từ biến môi trường lúc chạy, nên một image dùng
 * cho mọi môi trường; `images.remotePatterns` của Next thì ghi cứng host lúc build.
 *
 * Chỉ nhận đúng tên file backend sinh ra, và kiểu nội dung lấy theo tên đó chứ không theo kho.
 */
export async function fetchProductImage(fileName: string): Promise<Response> {
  const extension = FILE_NAME.exec(fileName)?.[1];
  if (!extension) return notFound();

  let stored: Response;
  try {
    stored = await fetch(`${imageOriginUrl()}/products/${fileName}`, {
      cache: 'no-store',
      signal: AbortSignal.timeout(10_000),
    });
  } catch {
    return unavailable();
  }
  if (stored.status === 404) return notFound();
  if (!stored.ok) return unavailable();

  return new Response(stored.body, {
    headers: {
      'Content-Type': CONTENT_TYPES[extension],
      'X-Content-Type-Options': 'nosniff',
      // mỗi lần tải lên là một tên mới, nội dung của một tên không bao giờ đổi
      'Cache-Control': 'public, max-age=31536000, immutable',
    },
  });
}

function notFound() {
  return new Response('Not found', { status: 404, headers: { 'Cache-Control': 'no-store' } });
}

function unavailable() {
  return new Response('Image storage unavailable', {
    status: 502,
    headers: { 'Cache-Control': 'no-store' },
  });
}

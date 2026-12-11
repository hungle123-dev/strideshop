import { parseSeedImageParams, renderSeedImage } from '@/features/devseed/server';

/** Ảnh SVG giữ chỗ cho sản phẩm seed (WEB-08). Nội dung chỉ phụ thuộc URL nên cache vĩnh viễn. */
export async function GET(
  _request: Request,
  ctx: RouteContext<'/seed-img/[kind]/[colors]/[code]/[n]'>,
) {
  const params = parseSeedImageParams(await ctx.params);
  if (!params) return new Response('Not found', { status: 404 });
  return new Response(renderSeedImage(params), {
    headers: {
      'Content-Type': 'image/svg+xml; charset=utf-8',
      'Cache-Control': 'public, max-age=31536000, immutable',
    },
  });
}

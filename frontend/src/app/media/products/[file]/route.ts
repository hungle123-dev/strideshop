import { fetchProductImage } from '@/features/catalog/server';

/** Ảnh sản phẩm admin tải lên (ADM-02); `next/image` đọc từ đây rồi thu nhỏ. */
export async function GET(_request: Request, ctx: RouteContext<'/media/products/[file]'>) {
  return fetchProductImage((await ctx.params).file);
}

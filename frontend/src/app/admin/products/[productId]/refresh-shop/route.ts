import { refreshShop } from '@/features/catalog/server';

/** Trang admin gọi sau khi lưu để cửa hàng bỏ bản cache cũ (WEB-15, M5 plan D-9). */
export async function POST(
  request: Request,
  { params }: RouteContext<'/admin/products/[productId]/refresh-shop'>,
): Promise<Response> {
  return refreshShop(request, (await params).productId);
}

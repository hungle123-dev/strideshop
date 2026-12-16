import { revalidateTag } from 'next/cache';
import { ApiError, apiData } from '@/shared/lib/api-client';
import { PRODUCT_LISTS_TAG, productTag } from '@/shared/lib/cache-tags';
import type { AdminProduct } from '../lib/types';

/**
 * Bỏ cache của một sản phẩm sau khi admin lưu (WEB-15, M5 plan D-9).
 *
 * URL này ai cũng gọi được, mà xóa cache liên tục là bắt backend làm lại mọi thứ. Vì vậy nó hỏi backend
 * bằng chính token của người gọi: không phải `ADMIN` thì backend từ chối và không có gì bị xóa. Mã phối
 * màu cũng lấy từ câu trả lời đó, không tin danh sách người gọi gửi lên.
 *
 * Token nằm trong body: nginx bỏ header `Authorization` của mọi request tới Next (INF-10).
 *
 * `expire: 0`: lần xem kế tiếp phải lấy bản mới, không trả bản cũ thêm lần nào.
 */
export async function refreshShop(request: Request, productId: string): Promise<Response> {
  const accessToken = await tokenOf(request);
  if (accessToken === null) return new Response(null, { status: 401 });

  let product: AdminProduct;
  try {
    product = await apiData<AdminProduct>(`/admin/products/${encodeURIComponent(productId)}`, {
      cache: 'no-store',
      headers: { Authorization: `Bearer ${accessToken}` },
    });
  } catch (error) {
    return new Response(null, { status: error instanceof ApiError ? error.status : 502 });
  }
  // trang của màu này có link tới các màu kia, nên màu nào cũng phải bỏ
  product.colorways.forEach(({ code }) => revalidateTag(productTag(code), { expire: 0 }));
  revalidateTag(PRODUCT_LISTS_TAG, { expire: 0 });
  return new Response(null, { status: 204 });
}

async function tokenOf(request: Request): Promise<string | null> {
  const body: unknown = await request.json().catch(() => null);
  const token = (body as { accessToken?: unknown } | null)?.accessToken;
  // chỉ nhận ký tự có trong JWT, vì chuỗi này đi vào một header
  return typeof token === 'string' && /^[\w.-]+$/.test(token) ? token : null;
}

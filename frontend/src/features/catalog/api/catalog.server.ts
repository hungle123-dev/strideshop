import { cacheLife, cacheTag } from 'next/cache';
import { ApiError, apiData } from '@/shared/lib/api-client';
import { productTag } from '@/shared/lib/cache-tags';
import type { CategoryNode, ProductDetail } from '../lib/types';

/**
 * Cây danh mục cho menu. Cache 300 s, khớp `Cache-Control: max-age=300` của API (WEB-02):
 * thêm danh mục trong DB thì menu đổi sau tối đa 5 phút.
 */
export async function getCategoryTree(): Promise<CategoryNode[]> {
  'use cache';
  cacheLife({ stale: 60, revalidate: 300, expire: 3600 });
  cacheTag('categories');
  return apiData<CategoryNode[]>('/categories/tree');
}

/**
 * Chi tiết sản phẩm theo mã colorway cho PDP; mã không có hoặc sản phẩm chưa publish → `null`.
 * Cache 600 s như ISR của PDP (docs/07 §1); tag `product:{code}` để làm mới ngay khi admin sửa (`refreshShop`).
 * Khối size/tồn kho được lấy lại ở client (`useProductStock`) nên không bị trễ theo cache này.
 */
export async function getProduct(code: string): Promise<ProductDetail | null> {
  'use cache';
  cacheLife({ stale: 60, revalidate: 600, expire: 86_400 });
  cacheTag(productTag(code));
  try {
    return await apiData<ProductDetail>(`/products/${encodeURIComponent(code)}`);
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) return null;
    throw error;
  }
}

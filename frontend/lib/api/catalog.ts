import { cacheLife, cacheTag } from 'next/cache';
import { apiData } from './client';
import type { CategoryNode } from './types';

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

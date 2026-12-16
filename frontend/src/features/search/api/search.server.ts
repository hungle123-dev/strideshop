import { cacheLife, cacheTag } from 'next/cache';
import { apiFetch, type PageResponse } from '@/shared/lib/api-client';
import { PRODUCT_LISTS_TAG } from '@/shared/lib/cache-tags';
import { routes } from '@/shared/lib/routes';
import { MAX_PAGE_SIZE, NEW_ARRIVALS_COUNT } from '../lib/search-config';
import type { ProductCardData } from '../lib/types';

/**
 * Danh sách sản phẩm cho PLP. `query` là chuỗi tham số đã chuẩn hóa (cùng bộ lọc → cùng chuỗi → cùng
 * mục cache). Cache 60 s (docs/07 §1): tổ hợp lọc vô hạn, nhưng trang hay xem được giữ lại.
 */
export async function searchProducts(query: string): Promise<PageResponse<ProductCardData>> {
  'use cache';
  cacheLife({ stale: 30, revalidate: 60, expire: 600 });
  cacheTag(PRODUCT_LISTS_TAG);
  return apiFetch<PageResponse<ProductCardData>>(`/products?${query}`);
}

/** Sản phẩm mới nhất cho Home (WEB-06), cache 300 s. */
export async function getNewArrivals(): Promise<ProductCardData[]> {
  'use cache';
  cacheLife({ stale: 60, revalidate: 300, expire: 3600 });
  cacheTag(PRODUCT_LISTS_TAG);
  const page = await apiFetch<PageResponse<ProductCardData>>(
    `/products?sort=newest&pageSize=${NEW_ARRIVALS_COUNT}`,
  );
  return page.content;
}

/** URL PDP của mọi colorway đã publish (canonical riêng từng màu) cho sitemap. Cache 1 ngày. */
export async function getAllProductPaths(): Promise<string[]> {
  'use cache';
  cacheLife('days');
  const page = (n: number) =>
    apiFetch<PageResponse<ProductCardData>>(
      `/products?sort=newest&page=${n}&pageSize=${MAX_PAGE_SIZE}`,
    );
  const first = await page(1);
  const rest = await Promise.all(
    Array.from({ length: first.totalPages - 1 }, (_, i) => page(i + 2)),
  );
  return [first, ...rest].flatMap((p) =>
    p.content.map((c) => routes.product(c.productSlug, c.colorwayCode)),
  );
}

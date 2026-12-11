import { cacheLife } from 'next/cache';
import { apiFetch, type PageResponse } from './client';
import type { ProductCard } from './types';

/** Số thẻ mỗi trang PLP (bội của 2, 3, 4 cột). */
export const PLP_PAGE_SIZE = 24;

/**
 * Danh sách sản phẩm cho PLP. `query` là chuỗi tham số đã chuẩn hóa (cùng bộ lọc → cùng chuỗi → cùng
 * mục cache). Cache 60 s (docs/07 §1): tổ hợp lọc vô hạn, nhưng trang hay xem được giữ lại.
 */
export async function searchProducts(query: string): Promise<PageResponse<ProductCard>> {
  'use cache';
  cacheLife({ stale: 30, revalidate: 60, expire: 600 });
  return apiFetch<PageResponse<ProductCard>>(`/products?${query}`);
}

/** 8 sản phẩm mới nhất cho Home (WEB-06), cache 300 s. */
export async function newArrivals(): Promise<ProductCard[]> {
  'use cache';
  cacheLife({ stale: 60, revalidate: 300, expire: 3600 });
  return (await apiFetch<PageResponse<ProductCard>>('/products?sort=newest&pageSize=8')).content;
}

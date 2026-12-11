import type { MetadataRoute } from 'next';
import { cacheLife } from 'next/cache';
import { connection } from 'next/server';
import { apiFetch, type PageResponse } from '@/lib/api/client';
import { getCategoryTree } from '@/lib/api/catalog';
import type { CategoryNode, ProductCard } from '@/lib/api/types';
import { siteUrl } from '@/lib/seo';

/** Cỡ trang lớn nhất API chấp nhận (UIPageRequestInput kẹp ở 96). */
const PAGE_SIZE = 96;

function flatten(nodes: CategoryNode[]): CategoryNode[] {
  return nodes.flatMap((n) => [n, ...flatten(n.children)]);
}

/** Mọi colorway đã publish, mỗi colorway một URL PDP (canonical riêng). Cache 1 ngày. */
async function allProductUrls(): Promise<string[]> {
  'use cache';
  cacheLife('days');
  const page = (n: number) =>
    apiFetch<PageResponse<ProductCard>>(`/products?sort=newest&page=${n}&pageSize=${PAGE_SIZE}`);
  const first = await page(1);
  const rest = await Promise.all(
    Array.from({ length: first.totalPages - 1 }, (_, i) => page(i + 2)),
  );
  return [first, ...rest].flatMap((p) =>
    p.content.map((c) => `/p/${c.productSlug}/${c.colorwayCode}`),
  );
}

/**
 * sitemap.xml (WEB-07, docs/07 §6): trang chủ, mọi danh mục, mọi PDP. Lấy khi có request
 * (`connection`) để `next build` không cần backend; backend lỗi thì vẫn trả phần có được.
 */
export default async function sitemap(): Promise<MetadataRoute.Sitemap> {
  await connection();
  const base = siteUrl();
  const paths = ['/'];
  try {
    paths.push(...flatten(await getCategoryTree()).map((c) => `/${c.slug}`));
    paths.push(...(await allProductUrls()));
  } catch {
    // backend không trả lời: sitemap tối thiểu, lần sau sẽ đủ
  }
  return paths.map((path) => ({ url: `${base}${path}` }));
}

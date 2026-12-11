import type { MetadataRoute } from 'next';
import { connection } from 'next/server';
import type { CategoryNode } from '@/features/catalog';
import { getCategoryTree } from '@/features/catalog/server';
import { getAllProductPaths } from '@/features/search/server';
import { routes } from '@/shared/lib/routes';
import { siteUrl } from '@/shared/lib/site';

const flatten = (nodes: CategoryNode[]): CategoryNode[] =>
  nodes.flatMap((n) => [n, ...flatten(n.children)]);

/**
 * sitemap.xml (WEB-07, docs/07 §6): trang chủ, mọi danh mục, mọi PDP. Lấy khi có request
 * (`connection`) để `next build` không cần backend; backend lỗi thì trả phần có được.
 */
export default async function sitemap(): Promise<MetadataRoute.Sitemap> {
  await connection();
  const paths: string[] = [routes.home];
  try {
    paths.push(...flatten(await getCategoryTree()).map((c) => routes.category(c.slug)));
    paths.push(...(await getAllProductPaths()));
  } catch (error) {
    console.error('sitemap incomplete', error);
  }
  return paths.map((path) => ({ url: `${siteUrl()}${path}` }));
}

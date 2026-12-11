import { routes } from '@/shared/lib/routes';
import type { BreadcrumbItem } from '@/shared/components/breadcrumb';
import type { CategoryNode } from './types';

/** Tìm danh mục theo slug, kèm đường đi từ gốc (Men › Shoes › Running). */
export function findCategory(tree: CategoryNode[], slug: string): CategoryNode[] | null {
  for (const node of tree) {
    if (node.slug === slug) return [node];
    const trail = findCategory(node.children, slug);
    if (trail) return [node, ...trail];
  }
  return null;
}

/** Như `findCategory` nhưng tìm theo id (PDP chỉ biết `categoryId`). */
export function findCategoryById(tree: CategoryNode[], id: string): CategoryNode[] | null {
  for (const node of tree) {
    if (node.id === id) return [node];
    const trail = findCategoryById(node.children, id);
    if (trail) return [node, ...trail];
  }
  return null;
}

/** Tên ghép của một nhánh: "Men Shoes Running". */
export const trailTitle = (trail: CategoryNode[]) => trail.map((c) => c.name).join(' ');

/** Đường đi danh mục thành các mục breadcrumb. */
export const trailBreadcrumb = (trail: CategoryNode[]): BreadcrumbItem[] =>
  trail.map((c) => ({ label: c.name, href: routes.category(c.slug) }));

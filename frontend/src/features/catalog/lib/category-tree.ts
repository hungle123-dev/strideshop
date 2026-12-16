import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import type { BreadcrumbItem } from '@/shared/components/breadcrumb';
import type { CategoryNode } from './types';

/** Tìm danh mục theo slug, kèm đường đi từ gốc (Nam › Giày › Giày chạy bộ). */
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

/** Tên đọc xuôi của một nhánh: "Giày chạy bộ nam"; danh mục gốc là "Đồ nam". */
export function trailTitle(trail: CategoryNode[]): string {
  const [root, last] = [trail[0], trail[trail.length - 1]];
  return trail.length > 1
    ? t.catalog.titleIn(last.name, root.name)
    : t.catalog.rootTitle(root.name);
}

/** Đường đi danh mục thành các mục breadcrumb. */
export const trailBreadcrumb = (trail: CategoryNode[]): BreadcrumbItem[] =>
  trail.map((c) => ({ label: c.name, href: routes.category(c.slug) }));

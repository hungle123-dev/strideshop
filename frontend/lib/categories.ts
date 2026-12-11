import type { CategoryNode } from '@/lib/api/types';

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

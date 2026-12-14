/**
 * Feature catalog: danh mục (menu, banner, lối vào) và trang chi tiết sản phẩm. Phần này dùng được
 * ở client và server; phần gọi API và Server Component ở `./server`.
 */
export { findCategory, trailBreadcrumb, trailTitle } from './lib/category-tree';
export type { CategoryNode } from './lib/types';

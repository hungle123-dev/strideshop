/**
 * Feature catalog: danh mục (menu, banner, lối vào) và trang chi tiết sản phẩm. Phần này dùng được
 * ở client và server; phần gọi API và Server Component ở `./server`.
 */
export { findCategory, findCategoryById, trailBreadcrumb, trailTitle } from './lib/category-tree';
export type { CategoryNode, ColorwaySummary, ProductDetail, ProductSize } from './lib/types';

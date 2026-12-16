/** Phần chỉ chạy ở server của catalog: fetch có cache, Server Component, metadata. */
export { getCategoryTree } from './api/catalog.server';
export { refreshShop } from './api/refresh-shop.server';
export { CategoryEntries, CategoryEntriesSkeleton } from './components/category-entries';
export { CategoryMenu } from './components/category-menu';
export { HomeHero } from './components/home-hero';
export { ProductDetailSkeleton, ProductDetailView } from './components/product-detail-view';
export { productMetadata } from './lib/product-metadata';
export { fetchProductImage } from './lib/product-image.server';

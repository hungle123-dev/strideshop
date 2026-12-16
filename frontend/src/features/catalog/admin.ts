/**
 * Màn hình quản trị sản phẩm (WEB-15), chỉ `app/admin` dùng. Không export ở `index.ts`: trang của khách
 * import `index.ts` thì phải tải cả form của admin (đo được 34 KB ở trang chủ và trang danh mục).
 */
export { CatalogOverview } from './components/admin/catalog-overview';
export { NewProduct } from './components/admin/new-product';
export { AdminProductList } from './components/admin/product-list';
export { AdminProductPage } from './components/admin/product-page';

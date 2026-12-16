import type { Schemas } from '@/shared/lib/api-types';

export type CategoryNode = Schemas['CategoryNodeResponse'];
export type ProductDetail = Schemas['ProductDetailResponse'];
export type ProductSize = Schemas['SizeResponse'];
export type ColorwaySummary = Schemas['ColorwaySummaryResponse'];

// Màn hình quản trị (WEB-15). API trả `null` cho `salePrice`, `description`, `releasedAt`, `imageUrl`,
// `parentId` khi trống, dù kiểu sinh ra không ghi `null`.
export type AdminProduct = Schemas['AdminProductResponse'];
export type AdminColorway = Schemas['AdminColorway'];
export type AdminSku = Schemas['AdminSku'];
export type AdminProductSummary = Schemas['AdminProductSummaryResponse'];
export type AdminCategory = Schemas['AdminCategoryResponse'];
export type ProductStatus = AdminProduct['status'];
export type ProductLastEdit = Schemas['ProductLastEditResponse'];
export type SkuStock = Schemas['SkuStockResponse'];
export type ProductRequest = Schemas['CreateProductRequest'];
export type EditColorwayRequest = Schemas['EditColorwayRequest'];
export type AddColorwayRequest = Schemas['AddColorwayRequest'];
export type AddSkuRequest = Schemas['AddSkuRequest'];
export type AdjustStockRequest = Schemas['AdjustStockRequest'];

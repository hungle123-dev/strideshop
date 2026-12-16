import type { AdminProduct, SkuStock } from './types';

export type PublishCheck = 'general' | 'colorway' | 'images' | 'sizes' | 'stock';

/**
 * Những gì sản phẩm cần để bán được, cùng luật với `Product.publish` ở backend: có màu đang hiện, và
 * màu nào đang hiện cũng phải có ảnh và size đang hiện. `stock` chỉ là nhắc: hết hàng vẫn bán được,
 * khách thấy "Hết hàng". Server vẫn là nơi quyết định.
 */
export function publishChecks(
  product: Pick<AdminProduct, 'colorways'>,
  stock: Pick<SkuStock, 'available'>[] = [],
): Record<PublishCheck, boolean> {
  const shown = product.colorways.filter(({ hidden }) => !hidden);
  return {
    general: true, // không có tên và danh mục thì không tạo được sản phẩm
    colorway: shown.length > 0,
    images: shown.length > 0 && shown.every(({ images }) => images.length > 0),
    sizes: shown.length > 0 && shown.every(({ skus }) => skus.some(({ hidden }) => !hidden)),
    stock: stock.some(({ available }) => available > 0),
  };
}

export const canPublish = ({ colorway, images, sizes }: Record<PublishCheck, boolean>) =>
  colorway && images && sizes;

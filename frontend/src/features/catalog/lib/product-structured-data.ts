import type { Money } from '@/shared/lib/api-types';
import { SITE_NAME } from '@/shared/lib/site';
import type { ProductDetail } from './types';

/**
 * JSON-LD `Product` + `Offer` cho PDP (WEB-07, docs/07 §6, NFR-SEO-01). Hàm thuần: nhận dữ liệu
 * API + URL tuyệt đối của trang, trả object JSON-LD (schema.org).
 */

/** JSON-LD ghi giá theo đơn vị chính (`2500000` VND, `19.99` USD), không phải đơn vị nhỏ nhất. */
function majorAmount(money: Money): string {
  const digits =
    new Intl.NumberFormat('en', { style: 'currency', currency: money.currency }).resolvedOptions()
      .maximumFractionDigits ?? 0;
  return (money.amount / 10 ** digits).toFixed(digits);
}

export function productJsonLd(product: ProductDetail, url: string) {
  const { colorway } = product;
  const price = colorway.price.sale ?? colorway.price.list;
  const inStock = colorway.sizes.some((s) => s.availability !== 'OUT');
  return {
    '@context': 'https://schema.org',
    '@type': 'Product',
    name: product.name,
    color: colorway.colorName,
    sku: colorway.code,
    url,
    image: colorway.images.map((image) => new URL(image, url).href), // ảnh seed là đường dẫn tương đối
    ...(product.description && { description: product.description }),
    brand: { '@type': 'Brand', name: SITE_NAME },
    offers: {
      '@type': 'Offer',
      url,
      priceCurrency: price.currency,
      price: majorAmount(price),
      availability: inStock ? 'https://schema.org/InStock' : 'https://schema.org/OutOfStock',
      itemCondition: 'https://schema.org/NewCondition',
    },
  };
}

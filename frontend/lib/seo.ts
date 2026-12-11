import type { CategoryNode, Money, ProductDetail } from '@/lib/api/types';

/**
 * Dữ liệu có cấu trúc cho máy tìm kiếm (WEB-07, docs/07 §6, NFR-SEO-01). Hàm thuần: nhận dữ liệu
 * API + URL tuyệt đối, trả object JSON-LD (schema.org) để `<JsonLd>` in ra.
 */

export function siteUrl(): string {
  return (process.env.SITE_URL ?? 'http://localhost:3000').replace(/\/$/, '');
}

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
    image: colorway.images,
    ...(product.description && { description: product.description }),
    brand: { '@type': 'Brand', name: 'StrideShop' },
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

/** Breadcrumb: Trang chủ › danh mục… › (trang hiện tại nếu có `current`). */
export function breadcrumbJsonLd(
  base: string,
  trail: CategoryNode[],
  current?: { name: string; url: string },
) {
  const items = [
    { name: 'Trang chủ', url: `${base}/` },
    ...trail.map((c) => ({ name: c.name, url: `${base}/${c.slug}` })),
    ...(current ? [current] : []),
  ];
  return {
    '@context': 'https://schema.org',
    '@type': 'BreadcrumbList',
    itemListElement: items.map((item, i) => ({
      '@type': 'ListItem',
      position: i + 1,
      name: item.name,
      item: item.url,
    })),
  };
}

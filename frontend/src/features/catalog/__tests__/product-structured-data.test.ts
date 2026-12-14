import { describe, expect, it } from 'vitest';
import { productJsonLd } from '../lib/product-structured-data';
import type { ProductDetail } from '../lib/types';

const product = {
  name: 'Zen Strike',
  productSlug: 'zen-strike',
  description: null,
  colorway: {
    code: 'ZS1',
    colorName: 'Đen',
    images: ['/seed-img/shoe/black/ZS1/1.svg', 'https://cdn.example/2.webp'],
    badges: [],
    price: {
      list: { amount: 2_500_000, currency: 'VND' },
      sale: { amount: 1_990_000, currency: 'VND' },
      discountPercent: 20,
    },
    sizes: [
      { skuId: 'a', label: '40', availability: 'OUT' },
      { skuId: 'b', label: '41', availability: 'LOW' },
    ],
  },
} as unknown as ProductDetail;

describe('productJsonLd', () => {
  it('Offer dùng giá đang bán, đơn vị chính, còn hàng nếu còn một size', () => {
    const ld = productJsonLd(product, 'https://shop/p/zen-strike/ZS1');
    expect(ld.offers).toMatchObject({
      price: '1990000',
      priceCurrency: 'VND',
      availability: 'https://schema.org/InStock',
    });
    expect(ld).not.toHaveProperty('description');
  });

  it('ảnh luôn là URL tuyệt đối: tương đối thì ghép domain của trang, tuyệt đối giữ nguyên', () => {
    expect(productJsonLd(product, 'https://shop/p/zen-strike/ZS1').image).toEqual([
      'https://shop/seed-img/shoe/black/ZS1/1.svg',
      'https://cdn.example/2.webp',
    ]);
  });

  it('hết mọi size → OutOfStock; USD có 2 chữ số lẻ', () => {
    const usd = {
      ...product,
      colorway: {
        ...product.colorway,
        price: { list: { amount: 1999, currency: 'USD' }, sale: null, discountPercent: null },
        sizes: [{ skuId: 'a', label: '40', availability: 'OUT' }],
      },
    } as ProductDetail;
    expect(productJsonLd(usd, 'https://shop/p/zen-strike/ZS1').offers).toMatchObject({
      price: '19.99',
      availability: 'https://schema.org/OutOfStock',
    });
  });
});

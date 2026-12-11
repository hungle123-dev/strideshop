import { describe, expect, it } from 'vitest';
import type { ProductDetail } from '@/lib/api/types';
import { breadcrumbJsonLd, productJsonLd } from './seo';

const product = {
  name: 'Zen Strike',
  productSlug: 'zen-strike',
  description: null,
  colorway: {
    code: 'ZS1',
    colorName: 'Đen',
    images: ['http://x/1.svg'],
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

  it('hết mọi size → OutOfStock; USD có 2 chữ số lẻ', () => {
    const usd = {
      ...product,
      colorway: {
        ...product.colorway,
        price: { list: { amount: 1999, currency: 'USD' }, sale: null, discountPercent: null },
        sizes: [{ skuId: 'a', label: '40', availability: 'OUT' }],
      },
    } as ProductDetail;
    expect(productJsonLd(usd, 'u').offers).toMatchObject({
      price: '19.99',
      availability: 'https://schema.org/OutOfStock',
    });
  });
});

describe('breadcrumbJsonLd', () => {
  it('đánh số từ 1, URL tuyệt đối, thêm trang hiện tại ở cuối', () => {
    const trail = [{ id: '1', name: 'Men', slug: 'men', path: 'men', children: [] }];
    const ld = breadcrumbJsonLd('https://shop', trail, { name: 'Zen', url: 'https://shop/p/z/1' });
    expect(ld.itemListElement.map((i) => [i.position, i.item])).toEqual([
      [1, 'https://shop/'],
      [2, 'https://shop/men'],
      [3, 'https://shop/p/z/1'],
    ]);
  });
});

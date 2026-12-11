import { describe, expect, it } from 'vitest';
import { breadcrumbJsonLd } from '../structured-data';

describe('breadcrumbJsonLd', () => {
  it('bắt đầu bằng Trang chủ, đánh số từ 1, URL tuyệt đối', () => {
    const ld = breadcrumbJsonLd('https://shop', [
      { label: 'Men', href: '/categories/men' },
      { label: 'Zen', href: '/products/z/1' },
    ]);
    expect(ld.itemListElement.map((i) => [i.position, i.name, i.item])).toEqual([
      [1, 'Trang chủ', 'https://shop/'],
      [2, 'Men', 'https://shop/categories/men'],
      [3, 'Zen', 'https://shop/products/z/1'],
    ]);
  });
});

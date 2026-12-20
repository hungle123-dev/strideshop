import type { CategoryNode } from '@/features/catalog';
import { FACET_VALUES } from '../lib/search-config';
import { SIZES, type MultiKey } from './filters';

export type FilterOptions = Record<MultiKey, readonly string[]>;

/**
 * Giá trị lọc hiện trên sidebar theo danh mục đang xem: trong "Shoes" chỉ size giày, trong
 * "Clothing" chỉ size áo; giới tính chỉ còn giới tính của nhánh và unisex. Khi tìm toàn cửa hàng
 * thì không giới hạn theo nhánh.
 */
export function filterOptions(trail: CategoryNode[]): FilterOptions {
  const paths = trail.map((c) => c.path);
  const isShoes = paths.some((p) => p.endsWith('/shoes'));
  const isApparel = paths.some((p) => p.endsWith('/clothing'));
  const rootGender = FACET_VALUES.gender.find((g) => g === trail[0]?.slug);
  return {
    gender: rootGender ? [rootGender, 'unisex'] : FACET_VALUES.gender,
    line: FACET_VALUES.line,
    sport: isApparel ? [] : FACET_VALUES.sport,
    color: FACET_VALUES.color,
    size: isShoes ? FACET_VALUES.shoeSize : isApparel ? FACET_VALUES.apparelSize : SIZES,
  };
}

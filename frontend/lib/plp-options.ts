import type { CategoryNode } from '@/lib/api/types';
import type { FilterOptions } from '@/components/plp/FilterPanel';
import { APPAREL_SIZES, COLORS, GENDERS, LINES, SHOE_SIZES, SIZES, SPORTS } from '@/lib/filters';

/**
 * Giá trị lọc hiện trên sidebar theo danh mục đang xem: trong "Shoes" chỉ size giày, trong
 * "Clothing" chỉ size áo; giới tính chỉ còn giới tính của nhánh và unisex. Tạm là hằng số khớp seed,
 * đếm theo giá trị (facet) để M6.
 */
export function filterOptions(trail: CategoryNode[]): FilterOptions {
  const paths = trail.map((c) => c.path);
  const isShoes = paths.some((p) => p.endsWith('/shoes'));
  const isApparel = paths.some((p) => p.endsWith('/clothing'));
  const rootGender = GENDERS.find((g) => g === trail[0]?.slug);
  return {
    gender: rootGender ? [rootGender, 'unisex'] : GENDERS,
    line: LINES,
    sport: isApparel ? [] : SPORTS,
    color: COLORS,
    size: isShoes ? SHOE_SIZES : isApparel ? APPAREL_SIZES : SIZES,
  };
}

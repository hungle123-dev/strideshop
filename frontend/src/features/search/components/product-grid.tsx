import { cn } from '@/shared/lib/utils';
import type { ProductCardData } from '../lib/types';
import { ProductCard } from './product-card';

const GRID = 'grid grid-cols-2 gap-x-2 gap-y-8 sm:gap-x-4 lg:gap-y-12';

/** Lưới thẻ sản phẩm dùng chung cho PLP và Home; `preloadFirst` cho ảnh LCP ở đầu trang. */
export function ProductGrid({
  cards,
  className = 'sm:grid-cols-3 xl:grid-cols-4',
  preloadFirst = false,
}: {
  cards: ProductCardData[];
  className?: string;
  preloadFirst?: boolean;
}) {
  return (
    <ul className={cn('mt-6', GRID, className)}>
      {cards.map((card, i) => (
        <li key={card.colorwayCode}>
          <ProductCard card={card} preload={preloadFirst && i === 0} />
        </li>
      ))}
    </ul>
  );
}

export function ProductGridSkeleton({
  count = 8,
  className = 'sm:grid-cols-3 lg:grid-cols-4',
}: {
  count?: number;
  className?: string;
}) {
  return (
    <ul className={cn('mt-6', GRID, className)} aria-busy="true">
      {Array.from({ length: count }, (_, i) => (
        <li key={i} className="aspect-square animate-pulse rounded-2xl bg-muted" />
      ))}
    </ul>
  );
}

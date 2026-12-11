import { Suspense } from 'react';
import { CategoryEntries, CategoryEntriesSkeleton, HomeHero } from '@/features/catalog/server';
import { NewArrivals } from '@/features/search/server';

/**
 * Home (WEB-06): banner tĩnh (prerender lúc build); lối vào danh mục và "Hàng mới" lấy khi có
 * request, cache như ISR ở docs/07 §1.
 */
export default function HomePage() {
  return (
    <>
      <HomeHero />
      <Suspense fallback={<CategoryEntriesSkeleton />}>
        <CategoryEntries />
      </Suspense>
      <NewArrivals />
    </>
  );
}

import { Suspense } from 'react';
import {
  CategoryEntries,
  CategoryEntriesSkeleton,
  HomeBenefits,
  HomeHero,
  MemberBanner,
  SportEntries,
} from '@/features/catalog/server';
import { ProductRail } from '@/features/search/server';
import { t } from '@/shared/i18n';

/**
 * Home (WEB-06): phần tĩnh prerender lúc build; lối vào danh mục và các dải sản phẩm lấy khi có
 * request, cache như ISR ở docs/07 §1.
 */
export default function HomePage() {
  return (
    <>
      <HomeHero />
      <Suspense fallback={null}>
        <HomeBenefits />
      </Suspense>
      <Suspense fallback={<CategoryEntriesSkeleton />}>
        <CategoryEntries />
      </Suspense>
      <ProductRail id="new-arrivals" title={t.home.newArrivals} query={{ sort: 'newest' }} />
      <SportEntries />
      <ProductRail id="on-sale" title={t.home.onSale} query={{ sort: 'newest', onSale: true }} />
      <MemberBanner />
      <ProductRail id="best-sellers" title={t.home.bestSellers} query={{ sort: 'top_sellers' }} />
    </>
  );
}

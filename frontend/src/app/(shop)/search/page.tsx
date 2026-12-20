import type { Metadata } from 'next';
import { Suspense } from 'react';
import { ProductListingSkeleton, ProductListingView } from '@/features/search/server';
import { t } from '@/shared/i18n';

export const metadata: Metadata = {
  title: t.listing.searchTitle,
  robots: { index: false },
};

export default function SearchPage(props: PageProps<'/search'>) {
  return (
    <Suspense fallback={<ProductListingSkeleton />}>
      <SearchListing {...props} />
    </Suspense>
  );
}

async function SearchListing({ searchParams }: PageProps<'/search'>) {
  return <ProductListingView searchParams={await searchParams} />;
}

import type { Metadata } from 'next';
import { Suspense } from 'react';
import {
  listingMetadata,
  ProductListingSkeleton,
  ProductListingView,
} from '@/features/search/server';

type Props = PageProps<'/categories/[slug]'>;

export async function generateMetadata({ params, searchParams }: Props): Promise<Metadata> {
  return listingMetadata((await params).slug, await searchParams);
}

/** PLP: đọc `params`/`searchParams` trong `<Suspense>` theo yêu cầu của Cache Components. */
export default function CategoryPage(props: Props) {
  return (
    <Suspense fallback={<ProductListingSkeleton />}>
      <CategoryListing {...props} />
    </Suspense>
  );
}

async function CategoryListing({ params, searchParams }: Props) {
  return <ProductListingView category={(await params).slug} searchParams={await searchParams} />;
}

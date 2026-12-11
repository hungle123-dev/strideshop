import type { Metadata } from 'next';
import { Suspense } from 'react';
import {
  ProductDetailSkeleton,
  ProductDetailView,
  productMetadata,
} from '@/features/catalog/server';

type Props = PageProps<'/products/[slug]/[code]'>;

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  return productMetadata((await params).code);
}

/** PDP: đọc `params` trong `<Suspense>` theo yêu cầu của Cache Components. */
export default function ProductPage(props: Props) {
  return (
    <Suspense fallback={<ProductDetailSkeleton />}>
      <ProductDetail {...props} />
    </Suspense>
  );
}

async function ProductDetail({ params }: Props) {
  const { slug, code } = await params;
  return <ProductDetailView slug={slug} code={code} />;
}

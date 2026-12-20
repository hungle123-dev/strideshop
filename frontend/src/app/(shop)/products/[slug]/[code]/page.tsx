import type { Metadata } from 'next';
import { Suspense } from 'react';
import { findCategoryById } from '@/features/catalog';
import {
  getCategoryTree,
  getProduct,
  ProductDetailSkeleton,
  ProductDetailView,
  productMetadata,
} from '@/features/catalog/server';
import { ProductRail } from '@/features/search/server';
import { t } from '@/shared/i18n';

type Props = PageProps<'/products/[slug]/[code]'>;

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  return productMetadata((await params).code);
}

/** PDP: đọc `params` trong `<Suspense>` theo yêu cầu của Cache Components. */
export default function ProductPage(props: Props) {
  return (
    <>
      <Suspense fallback={<ProductDetailSkeleton />}>
        <ProductDetail {...props} />
      </Suspense>
      <Suspense fallback={null}>
        <Related {...props} />
      </Suspense>
    </>
  );
}

async function ProductDetail({ params }: Props) {
  const { slug, code } = await params;
  return <ProductDetailView slug={slug} code={code} />;
}

/** Mẫu bán chạy cùng danh mục và dòng sản phẩm. Ghép ở đây vì `search` đã dùng `catalog`, gọi ngược lại là vòng. */
async function Related({ params }: Props) {
  const product = await getProduct((await params).code);
  if (!product) return null;
  const category = findCategoryById(await getCategoryTree(), product.categoryId)?.at(-1);
  if (!category) return null;
  return (
    <ProductRail
      id="related"
      title={t.productDetail.related}
      query={{ sort: 'top_sellers', category: category.slug, line: product.line }}
      exclude={product.productSlug}
    />
  );
}

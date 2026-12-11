import type { Metadata } from 'next';
import Link from 'next/link';
import { notFound, permanentRedirect } from 'next/navigation';
import { Suspense } from 'react';
import { badgeLabel } from '@/components/product/badges';
import { ColorSwatches } from '@/components/product/ColorSwatches';
import { Gallery } from '@/components/product/Gallery';
import { PriceTag } from '@/components/product/PriceTag';
import { ProductPurchase } from '@/components/product/ProductPurchase';
import { getCategoryTree, getProduct } from '@/lib/api/catalog';
import { JsonLd } from '@/components/seo/JsonLd';
import { findCategoryById } from '@/lib/categories';
import { breadcrumbJsonLd, productJsonLd, siteUrl } from '@/lib/seo';

type Props = PageProps<'/p/[slug]/[code]'>;

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const { code } = await params;
  const product = await getProduct(code);
  if (!product) return {};
  const { colorway } = product;
  const title = `${product.name} — ${colorway.colorName}`;
  const description =
    product.description ?? `${product.name} màu ${colorway.colorName} tại StrideShop.`;
  return {
    title,
    description,
    alternates: { canonical: `/p/${product.productSlug}/${colorway.code}` },
    openGraph: { title, description, type: 'website', images: colorway.images.slice(0, 1) },
  };
}

/**
 * PDP (WEB-05): dữ liệu sản phẩm cache 600 s (`getProduct`), tương đương ISR ở docs/07 §1 — mã chưa
 * ai xem thì render lần đầu khi có request rồi giữ lại. Size/tồn kho lấy lại ở client.
 */
export default function ProductPage(props: Props) {
  return (
    <Suspense fallback={<PdpSkeleton />}>
      <ProductDetailView {...props} />
    </Suspense>
  );
}

async function ProductDetailView({ params }: Props) {
  const { slug, code } = await params;
  const product = await getProduct(code);
  if (!product) notFound();
  const { colorway } = product;
  // slug sai (gõ tay, slug đã đổi) → URL đúng, để mỗi sản phẩm chỉ có một địa chỉ (docs/07 §6)
  if (slug !== product.productSlug) permanentRedirect(`/p/${product.productSlug}/${colorway.code}`);
  const trail = findCategoryById(await getCategoryTree(), product.categoryId) ?? [];
  const url = `${siteUrl()}/p/${product.productSlug}/${colorway.code}`;

  return (
    <div className="mx-auto max-w-7xl px-4 py-6">
      <JsonLd data={productJsonLd(product, url)} />
      <JsonLd data={breadcrumbJsonLd(siteUrl(), trail, { name: product.name, url })} />
      <nav aria-label="Breadcrumb" className="text-sm text-muted-foreground">
        <ol className="flex flex-wrap gap-1">
          <li>
            <Link href="/" className="hover:underline">
              Trang chủ
            </Link>
          </li>
          {trail.map((c) => (
            <li key={c.id} className="before:mr-1 before:content-['/']">
              <Link href={`/${c.slug}`} className="hover:underline">
                {c.name}
              </Link>
            </li>
          ))}
        </ol>
      </nav>

      <div className="mt-4 grid gap-8 lg:grid-cols-[3fr_2fr]">
        <Gallery key={colorway.code} images={colorway.images} alt={product.name} />

        <div className="space-y-6">
          <div>
            {colorway.badges.length > 0 && (
              <p className="mb-2 flex gap-2 text-xs font-semibold uppercase">
                {colorway.badges.map((b) => (
                  <span key={b} className="bg-muted px-1.5 py-0.5">
                    {badgeLabel(b)}
                  </span>
                ))}
              </p>
            )}
            <h1 className="font-heading text-4xl font-bold uppercase">{product.name}</h1>
            <PriceTag price={colorway.price} className="mt-2 text-lg" />
          </div>

          <ColorSwatches
            slug={product.productSlug}
            current={{
              code: colorway.code,
              colorName: colorway.colorName,
              imageUrl: colorway.images[0] ?? null,
            }}
            others={product.otherColorways}
          />

          <ProductPurchase key={colorway.code} code={colorway.code} sizes={colorway.sizes} />

          {product.description && (
            <section>
              <h2 className="font-heading text-xl font-semibold uppercase">Mô tả</h2>
              <p className="mt-2 text-muted-foreground">{product.description}</p>
            </section>
          )}
          <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-sm">
            <dt className="text-muted-foreground">Mã sản phẩm</dt>
            <dd>{colorway.code}</dd>
            {Object.entries(product.attributes).map(([key, value]) => (
              <div key={key} className="contents">
                <dt className="text-muted-foreground capitalize">{key}</dt>
                <dd className="capitalize">{value}</dd>
              </div>
            ))}
          </dl>
        </div>
      </div>
    </div>
  );
}

function PdpSkeleton() {
  return (
    <div className="mx-auto grid max-w-7xl gap-8 px-4 py-6 lg:grid-cols-[3fr_2fr]" aria-busy="true">
      <div className="aspect-square animate-pulse bg-muted" />
      <div className="space-y-4">
        <div className="h-10 w-3/4 animate-pulse bg-muted" />
        <div className="h-6 w-1/3 animate-pulse bg-muted" />
        <div className="h-40 animate-pulse bg-muted" />
      </div>
    </div>
  );
}

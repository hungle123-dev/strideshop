import { notFound, permanentRedirect } from 'next/navigation';
import { Breadcrumb } from '@/shared/components/breadcrumb';
import { JsonLd } from '@/shared/components/json-ld';
import { PriceTag } from '@/shared/components/price-tag';
import { badgeLabel, t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { siteUrl } from '@/shared/lib/site';
import { getCategoryTree, getProduct } from '../api/catalog.server';
import { findCategoryById, trailBreadcrumb } from '../lib/category-tree';
import { productJsonLd } from '../lib/product-structured-data';
import { ColorSwatches } from './color-swatches';
import { ProductGallery } from './product-gallery';
import { PurchasePanel } from './purchase-panel';

/**
 * PDP (WEB-05): dữ liệu sản phẩm cache 600 s (`getProduct`), tương đương ISR ở docs/07 §1. Trang gọi
 * component này trong `<Suspense>` vì nó đọc `params`. Size/tồn kho lấy lại ở client.
 */
export async function ProductDetailView({ slug, code }: { slug: string; code: string }) {
  const product = await getProduct(code);
  if (!product) notFound();
  const { colorway } = product;
  const path = routes.product(product.productSlug, colorway.code);
  // slug sai (gõ tay, slug đã đổi) → URL đúng, để mỗi sản phẩm chỉ có một địa chỉ (docs/07 §6)
  if (slug !== product.productSlug) permanentRedirect(path);
  const trail = findCategoryById(await getCategoryTree(), product.categoryId) ?? [];

  return (
    <div className="mx-auto max-w-7xl px-4 py-6">
      <JsonLd data={productJsonLd(product, `${siteUrl()}${path}`)} />
      <Breadcrumb items={trailBreadcrumb(trail)} current={{ label: product.name, href: path }} />

      <div className="mt-4 grid gap-8 lg:grid-cols-[3fr_2fr]">
        <ProductGallery key={colorway.code} images={colorway.images} alt={product.name} />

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

          <PurchasePanel key={colorway.code} code={colorway.code} sizes={colorway.sizes} />

          {product.description && (
            <section>
              <h2 className="font-heading text-xl font-semibold uppercase">
                {t.productDetail.description}
              </h2>
              <p className="mt-2 text-muted-foreground">{product.description}</p>
            </section>
          )}
          <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-sm">
            <dt className="text-muted-foreground">{t.productDetail.code}</dt>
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

export function ProductDetailSkeleton() {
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

import { Banknote, ChevronDown, Truck, Undo2 } from 'lucide-react';
import { notFound, permanentRedirect } from 'next/navigation';
import { WishlistButton } from '@/features/cart';
import { Breadcrumb } from '@/shared/components/breadcrumb';
import { JsonLd } from '@/shared/components/json-ld';
import { PriceTag } from '@/shared/components/price-tag';
import { badgeLabel, t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { shippingTerms } from '@/shared/lib/shipping-policy.server';
import { siteUrl } from '@/shared/lib/site';
import { getCategoryTree, getProduct } from '../api/catalog.server';
import { findCategoryById, trailBreadcrumb } from '../lib/category-tree';
import { productJsonLd } from '../lib/product-structured-data';
import { ColorSwatches } from './color-swatches';
import { ProductGallery } from './product-gallery';
import { PurchasePanel, SoldOutLabel } from './purchase-panel';

/**
 * Phí và cách trả tiền nằm ngay dưới nút mua: khách biết trước tổng phải trả. Con số lấy từ server
 * (REV-07, U-12), không chép sang web.
 */
async function services() {
  const terms = await shippingTerms();
  return [
    {
      icon: Truck,
      text: terms
        ? t.productDetail.shippingFee(terms.fee, terms.freeFrom)
        : t.productDetail.shippingFeeUnknown,
    },
    { icon: Banknote, text: t.productDetail.payOnDelivery },
    { icon: Undo2, text: t.productDetail.selfCancel },
  ];
}

const facetTitles: Record<string, string> = t.listing.facetTitles;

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
  const SERVICES = await services();

  return (
    <div className="shell py-6">
      <JsonLd data={productJsonLd(product, `${siteUrl()}${path}`)} />
      <Breadcrumb items={trailBreadcrumb(trail)} current={{ label: product.name, href: path }} />

      <div className="mt-6 grid gap-8 lg:grid-cols-[1.4fr_1fr] lg:gap-12">
        <div className="lg:self-start">
          <ProductGallery key={colorway.code} images={colorway.images} alt={product.name} />
        </div>

        <div className="space-y-6 lg:sticky lg:top-24 lg:self-start">
          <div>
            {colorway.badges.length > 0 && (
              <p className="mb-3 flex gap-2 text-xs font-semibold">
                {colorway.badges.map((b) => (
                  <span key={b} className="rounded-full bg-muted px-2.5 py-1">
                    {badgeLabel(b)}
                  </span>
                ))}
              </p>
            )}
            <div className="flex items-start justify-between gap-3">
              <h1 className="page-title">{product.name}</h1>
              <WishlistButton code={colorway.code} name={product.name} />
            </div>
            <PriceTag price={colorway.price} className="mt-3 text-2xl" />
            <SoldOutLabel code={colorway.code} sizes={colorway.sizes} />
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

          <ul className="space-y-3 border-t pt-5 text-sm">
            {SERVICES.map(({ icon: Icon, text }) => (
              <li key={text} className="flex gap-3">
                <Icon aria-hidden className="size-5 shrink-0" strokeWidth={1.75} />
                {text}
              </li>
            ))}
          </ul>

          <div className="divide-y border-y">
            {product.description && (
              <Section title={t.productDetail.description}>
                <p className="text-muted-foreground">{product.description}</p>
              </Section>
            )}
            <Section title={t.productDetail.specs}>
              <dl className="grid grid-cols-[auto_1fr] gap-x-6 gap-y-2 text-sm">
                <dt className="text-muted-foreground">{t.productDetail.code}</dt>
                <dd>{colorway.code}</dd>
                {Object.entries(product.attributes).map(([key, value]) => (
                  <div key={key} className="contents">
                    <dt className="text-muted-foreground first-letter:uppercase">
                      {facetTitles[key] ?? key}
                    </dt>
                    <dd className="first-letter:uppercase">
                      {t.listing.facetValues[key]?.[value] ?? value}
                    </dd>
                  </div>
                ))}
              </dl>
            </Section>
          </div>
        </div>
      </div>
    </div>
  );
}

/** Mở sẵn: thu gọn được, nhưng không giấu thông tin sau một cú bấm. */
function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <details open className="group py-5">
      <summary className="flex cursor-pointer list-none items-center justify-between">
        <h2 className="font-semibold">{title}</h2>
        <ChevronDown aria-hidden className="size-5 transition-transform group-open:rotate-180" />
      </summary>
      <div className="mt-3">{children}</div>
    </details>
  );
}

export function ProductDetailSkeleton() {
  return (
    <div className="shell grid gap-8 py-6 lg:grid-cols-[1.4fr_1fr]" aria-busy="true">
      <div className="aspect-square animate-pulse rounded-3xl bg-muted" />
      <div className="space-y-4">
        <div className="h-10 w-3/4 animate-pulse bg-muted" />
        <div className="h-6 w-1/3 animate-pulse bg-muted" />
        <div className="h-40 animate-pulse bg-muted" />
      </div>
    </div>
  );
}

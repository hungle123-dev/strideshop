import type { Metadata } from 'next';
import Link from 'next/link';
import { notFound } from 'next/navigation';
import { Suspense } from 'react';
import { AppliedFilters } from '@/components/plp/AppliedFilters';
import { FilterProvider, PendingResults } from '@/components/plp/FilterContext';
import { FilterPanel } from '@/components/plp/FilterPanel';
import { MobileFilters } from '@/components/plp/MobileFilters';
import { JsonLd } from '@/components/seo/JsonLd';
import { Pagination } from '@/components/plp/Pagination';
import { SortSelect } from '@/components/plp/SortSelect';
import { ProductCard } from '@/components/product/ProductCard';
import { getCategoryTree } from '@/lib/api/catalog';
import { PLP_PAGE_SIZE, searchProducts } from '@/lib/api/search';
import { findCategory } from '@/lib/categories';
import { filtersQuery, parseFilters, toApiQuery, updateFilters } from '@/lib/filters';
import { filterOptions } from '@/lib/plp-options';
import { breadcrumbJsonLd, siteUrl } from '@/lib/seo';

type Props = PageProps<'/[category]'>;

async function loadCategory(slug: string) {
  const trail = findCategory(await getCategoryTree(), slug);
  if (!trail) notFound();
  return trail;
}

export async function generateMetadata({ params, searchParams }: Props): Promise<Metadata> {
  const { category } = await params;
  const { page } = parseFilters(await searchParams);
  const trail = findCategory(await getCategoryTree(), category);
  if (!trail) return {};
  const title = trail.map((c) => c.name).join(' ');
  return {
    title: page > 1 ? `${title} — trang ${page}` : title,
    description: `Mua ${title} tại StrideShop: lọc theo size, màu, giá; giao hàng toàn quốc.`,
    // canonical bỏ bộ lọc/sắp xếp, chỉ giữ trang (docs/07 §6)
    alternates: { canonical: page > 1 ? `/${category}?page=${page}` : `/${category}` },
  };
}

/**
 * PLP (WEB-03, WEB-04): bộ lọc, sắp xếp, trang đều nằm trên URL (`lib/filters.ts`). SSR động vì
 * đọc `searchParams` (docs/07 §1, ADR-0004); danh sách cache 60 s ở `searchProducts`. Phần đọc
 * tham số nằm trong `<Suspense>` theo yêu cầu của Cache Components.
 */
export default function CategoryPage(props: Props) {
  return (
    <Suspense fallback={<PlpSkeleton />}>
      <ProductListing {...props} />
    </Suspense>
  );
}

async function ProductListing({ params, searchParams }: Props) {
  const { category } = await params;
  const filters = parseFilters(await searchParams);
  const trail = await loadCategory(category);
  const result = await searchProducts(toApiQuery(category, filters, PLP_PAGE_SIZE));
  const hrefFor = (p: number) => `/${category}${filtersQuery(updateFilters(filters, { page: p }))}`;

  return (
    <FilterProvider filters={filters}>
      <div className="mx-auto max-w-7xl px-4 py-6">
        <JsonLd data={breadcrumbJsonLd(siteUrl(), trail)} />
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
        <h1 className="mt-3 font-heading text-4xl font-bold uppercase">
          {trail.map((c) => c.name).join(' ')}{' '}
          <span className="text-xl font-semibold text-muted-foreground">
            ({result.totalElements})
          </span>
        </h1>

        <div className="mt-6 lg:grid lg:grid-cols-[14rem_1fr] lg:gap-8">
          <aside aria-label="Bộ lọc" className="hidden lg:block">
            <FilterPanel options={filterOptions(trail)} />
          </aside>
          <div>
            <div className="flex flex-wrap items-start justify-between gap-3">
              <AppliedFilters />
              <div className="ml-auto flex gap-2">
                <MobileFilters category={category} options={filterOptions(trail)} />
                <SortSelect />
              </div>
            </div>
            <PendingResults>
              {result.content.length === 0 ? (
                <p className="mt-10 text-muted-foreground">
                  Không có sản phẩm nào khớp bộ lọc ở trang này.{' '}
                  {filters.page > 1 && (
                    <Link href={hrefFor(1)} className="underline">
                      Về trang đầu
                    </Link>
                  )}
                </p>
              ) : (
                <ul className="mt-4 grid grid-cols-2 gap-x-3 gap-y-8 sm:grid-cols-3 xl:grid-cols-4">
                  {result.content.map((card, i) => (
                    <li key={card.colorwayCode}>
                      <ProductCard card={card} preload={i === 0} />
                    </li>
                  ))}
                </ul>
              )}
              <Pagination current={filters.page} total={result.totalPages} hrefFor={hrefFor} />
            </PendingResults>
          </div>
        </div>
      </div>
    </FilterProvider>
  );
}

function PlpSkeleton() {
  return (
    <div className="mx-auto max-w-7xl px-4 py-6" aria-busy="true">
      <div className="h-4 w-48 animate-pulse bg-muted" />
      <div className="mt-4 h-10 w-72 animate-pulse bg-muted" />
      <ul className="mt-6 grid grid-cols-2 gap-x-3 gap-y-8 sm:grid-cols-3 lg:grid-cols-4">
        {Array.from({ length: 8 }, (_, i) => (
          <li key={i} className="aspect-square animate-pulse bg-muted" />
        ))}
      </ul>
    </div>
  );
}

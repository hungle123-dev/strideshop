import Link from 'next/link';
import { notFound } from 'next/navigation';
import { Suspense } from 'react';
import { findCategory, trailBreadcrumb, trailTitle } from '@/features/catalog';
import { getCategoryTree } from '@/features/catalog/server';
import { Breadcrumb } from '@/shared/components/breadcrumb';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { searchProducts } from '../api/search.server';
import { getFacets } from '../api/facets';
import { FilterProvider, PendingResults } from './filter-context';
import { filterOptions, type FilterOptions } from '../lib/filter-options';
import {
  clearFilters,
  countActive,
  parseFilters,
  searchTerm,
  type RawParams,
} from '../lib/filters';
import {
  facetQuery,
  listingHref,
  type ListingScope,
  pageHref,
  toApiQuery,
} from '../lib/listing-urls';
import type { FacetCounts } from '../lib/types';
import { AppliedFilters } from './applied-filters';
import { FilterPanel } from './filter-panel';
import { FilterSheet } from './filter-sheet';
import { ProductGrid, ProductGridSkeleton } from './product-grid';
import { Pagination } from '@/shared/components/pagination';
import { SortSelect } from './sort-select';

/**
 * PLP (WEB-03, WEB-04): bộ lọc, sắp xếp, trang đều nằm trên URL (`lib/filters.ts`). Trang gọi
 * component này bên trong `<Suspense>` vì nó đọc `searchParams` (Cache Components); danh sách cache
 * 60 s ở `searchProducts`.
 */
export async function ProductListingView({
  category,
  searchParams,
}: {
  category?: string;
  searchParams: RawParams;
}) {
  const filters = parseFilters(searchParams);
  const scope: ListingScope =
    category === undefined ? { q: searchTerm(searchParams) } : { category };
  const trail = 'category' in scope ? findCategory(await getCategoryTree(), scope.category) : [];
  if (!trail) notFound();
  // Khởi động hai request cùng lúc. Facet chậm hay lỗi vẫn xem và lọc được danh sách.
  const query = facetQuery(scope, filters);
  const facets = getFacets(query).catch(() => undefined);
  const result = await searchProducts(toApiQuery(scope, filters));
  const children = trail.at(-1)?.children ?? [];
  const options = filterOptions(trail);
  const hrefFor = (page: number) => pageHref(scope, filters, page);
  if ('q' in scope && scope.q && result.totalElements === 0 && countActive(filters) === 0) {
    return (
      <div className="shell flex min-h-[60vh] flex-col items-center justify-center py-12 text-center">
        <h1 className="page-title wrap-anywhere">{t.listing.noSearchResults(scope.q)}</h1>
        <form action={routes.search('')} className="mt-5 flex w-full max-w-lg flex-wrap gap-3">
          <input
            type="search"
            name="q"
            defaultValue={scope.q}
            aria-label={t.listing.editSearch}
            className="min-w-0 flex-1 rounded-lg border px-3 py-2"
          />
          <button className="rounded-lg bg-primary px-5 py-2 text-primary-foreground" type="submit">
            {t.searchBox.submit}
          </button>
        </form>
        <Link href={routes.search('')} className="mt-5 inline-block underline">
          {t.listing.browseAll}
        </Link>
      </div>
    );
  }
  const title = 'q' in scope ? t.listing.searchResults(scope.q) : trailTitle(trail);

  return (
    <FilterProvider scope={scope} filters={filters}>
      <div className="shell py-6">
        <Breadcrumb items={trailBreadcrumb(trail)} />
        <h1 className="mt-4 page-title wrap-anywhere">
          {title}{' '}
          <span className="text-xl font-semibold text-muted-foreground">
            ({result.totalElements})
          </span>
        </h1>
        {children.length > 0 && (
          <nav aria-label={t.catalog.subcategories} className="mt-5">
            <ul className="flex flex-wrap gap-2">
              {children.map((child) => (
                <li key={child.id}>
                  <Link
                    href={routes.category(child.slug)}
                    className="inline-flex h-11 items-center rounded-sm bg-muted px-5 text-sm font-medium transition-colors hover:bg-foreground hover:text-background"
                  >
                    {child.name}
                  </Link>
                </li>
              ))}
            </ul>
          </nav>
        )}

        <div className="mt-6 lg:grid lg:grid-cols-[14rem_minmax(0,1fr)] lg:gap-8">
          <aside aria-label={t.listing.filters} className="hidden lg:block">
            <Suspense fallback={<FilterPanel options={options} />}>
              <CountedFilters options={options} facets={facets} />
            </Suspense>
          </aside>
          <div>
            <div className="flex flex-wrap items-start justify-between gap-3">
              <AppliedFilters />
              <div className="ml-auto flex flex-wrap justify-end gap-2">
                <FilterSheet options={options} />
                <SortSelect />
              </div>
            </div>
            <PendingResults>
              {/* thẻ sản phẩm là h3: cần h2 để thứ bậc tiêu đề không nhảy cấp (Lighthouse a11y) */}
              <h2 className="sr-only">{t.listing.resultsHeading}</h2>
              {result.content.length === 0 ? (
                <div className="mt-6 space-y-3 rounded-2xl bg-muted px-6 py-16 text-center">
                  <p className="font-semibold">{t.listing.noMatches}</p>
                  {result.totalElements > 0 ? (
                    <Link href={hrefFor(1)} className="underline underline-offset-4">
                      {t.listing.backToFirstPage}
                    </Link>
                  ) : countActive(filters) > 0 ? (
                    <Link
                      href={listingHref(scope, clearFilters(filters))}
                      className="underline underline-offset-4"
                    >
                      {t.listing.resetFilters}
                    </Link>
                  ) : (
                    <>
                      <p className="text-muted-foreground">
                        {'q' in scope ? t.listing.tryAnotherSearch : t.listing.emptyCategory}
                      </p>
                      <Link href={routes.search('')} className="underline underline-offset-4">
                        {t.listing.browseAll}
                      </Link>
                    </>
                  )}
                </div>
              ) : (
                <ProductGrid cards={result.content} preloadFirst className="sm:grid-cols-3" />
              )}
              <Pagination current={filters.page} total={result.totalPages} hrefFor={hrefFor} />
            </PendingResults>
          </div>
        </div>
      </div>
    </FilterProvider>
  );
}

async function CountedFilters({
  options,
  facets,
}: {
  options: FilterOptions;
  facets: Promise<FacetCounts | undefined>;
}) {
  return <FilterPanel options={options} facets={await facets} />;
}

export function ProductListingSkeleton() {
  return (
    <div className="shell py-6" aria-busy="true">
      <div className="h-4 w-48 animate-pulse bg-muted" />
      <div className="mt-4 h-10 w-72 animate-pulse bg-muted" />
      <ProductGridSkeleton />
    </div>
  );
}

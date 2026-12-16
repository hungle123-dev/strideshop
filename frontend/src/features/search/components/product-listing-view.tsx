import Link from 'next/link';
import { notFound } from 'next/navigation';
import { findCategory, trailBreadcrumb, trailTitle } from '@/features/catalog';
import { getCategoryTree } from '@/features/catalog/server';
import { Breadcrumb } from '@/shared/components/breadcrumb';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { searchProducts } from '../api/search.server';
import { FilterProvider, PendingResults } from './filter-context';
import { filterOptions } from '../lib/filter-options';
import { parseFilters, type RawParams } from '../lib/filters';
import { pageHref, toApiQuery } from '../lib/listing-urls';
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
  category: string;
  searchParams: RawParams;
}) {
  const filters = parseFilters(searchParams);
  const trail = findCategory(await getCategoryTree(), category);
  if (!trail) notFound();
  const result = await searchProducts(toApiQuery(category, filters));
  const children = trail.at(-1)?.children ?? [];
  const options = filterOptions(trail);
  const hrefFor = (page: number) => pageHref(category, filters, page);

  return (
    <FilterProvider category={category} filters={filters}>
      <div className="shell py-6">
        <Breadcrumb items={trailBreadcrumb(trail)} />
        <h1 className="mt-4 page-title">
          {trailTitle(trail)}{' '}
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
                    className="inline-flex h-11 items-center rounded-full bg-muted px-5 text-sm font-medium transition-colors hover:bg-foreground hover:text-background"
                  >
                    {child.name}
                  </Link>
                </li>
              ))}
            </ul>
          </nav>
        )}

        <div className="mt-6 lg:grid lg:grid-cols-[15rem_1fr] lg:gap-10">
          <aside aria-label={t.listing.filters} className="hidden lg:block lg:border-r lg:pr-6">
            <FilterPanel options={options} />
          </aside>
          <div>
            <div className="flex flex-wrap items-start justify-between gap-3">
              <AppliedFilters />
              <div className="ml-auto flex gap-2">
                <FilterSheet category={category} options={options} />
                <SortSelect />
              </div>
            </div>
            <PendingResults>
              {/* thẻ sản phẩm là h3: cần h2 để thứ bậc tiêu đề không nhảy cấp (Lighthouse a11y) */}
              <h2 className="sr-only">{t.listing.resultsHeading}</h2>
              {result.content.length === 0 ? (
                <p className="mt-6 rounded-2xl bg-muted px-6 py-16 text-center text-muted-foreground">
                  {t.listing.noResults}{' '}
                  {filters.page > 1 && (
                    <Link href={hrefFor(1)} className="underline">
                      {t.listing.backToFirstPage}
                    </Link>
                  )}
                </p>
              ) : (
                <ProductGrid cards={result.content} preloadFirst />
              )}
              <Pagination current={filters.page} total={result.totalPages} hrefFor={hrefFor} />
            </PendingResults>
          </div>
        </div>
      </div>
    </FilterProvider>
  );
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

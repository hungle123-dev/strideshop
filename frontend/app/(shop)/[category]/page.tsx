import type { Metadata } from 'next';
import Link from 'next/link';
import { notFound } from 'next/navigation';
import { Suspense } from 'react';
import { Pagination } from '@/components/plp/Pagination';
import { ProductCard } from '@/components/product/ProductCard';
import { getCategoryTree } from '@/lib/api/catalog';
import { PLP_PAGE_SIZE, searchProducts } from '@/lib/api/search';
import { findCategory } from '@/lib/categories';

type Props = PageProps<'/[category]'>;

/** `?page=` đếm từ 1; giá trị lạ về trang 1 thay vì làm vỡ trang. */
function parsePage(raw: string | string[] | undefined): number {
  const value = Array.isArray(raw) ? raw[0] : raw;
  const page = Number(value);
  return Number.isInteger(page) && page >= 1 ? page : 1;
}

async function loadCategory(slug: string) {
  const trail = findCategory(await getCategoryTree(), slug);
  if (!trail) notFound();
  return trail;
}

export async function generateMetadata({ params, searchParams }: Props): Promise<Metadata> {
  const { category } = await params;
  const page = parsePage((await searchParams).page);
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
 * PLP (WEB-03): SSR động vì đọc `searchParams` (docs/07 §1, ADR-0004); danh sách cache 60 s ở
 * `searchProducts`. Phần đọc tham số nằm trong `<Suspense>` theo yêu cầu của Cache Components.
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
  const page = parsePage((await searchParams).page);
  const trail = await loadCategory(category);
  const result = await searchProducts(
    new URLSearchParams({
      category,
      page: String(page),
      pageSize: String(PLP_PAGE_SIZE),
    }).toString(),
  );
  const hrefFor = (p: number) => (p > 1 ? `/${category}?page=${p}` : `/${category}`);

  return (
    <div className="mx-auto max-w-7xl px-4 py-6">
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

      {result.content.length === 0 ? (
        <p className="mt-10 text-muted-foreground">
          Không có sản phẩm nào ở trang này.{' '}
          <Link href={hrefFor(1)} className="underline">
            Về trang đầu
          </Link>
        </p>
      ) : (
        <ul className="mt-6 grid grid-cols-2 gap-x-3 gap-y-8 sm:grid-cols-3 lg:grid-cols-4">
          {result.content.map((card, i) => (
            <li key={card.colorwayCode}>
              <ProductCard card={card} preload={i === 0} />
            </li>
          ))}
        </ul>
      )}

      <Pagination current={page} total={result.totalPages} hrefFor={hrefFor} />
    </div>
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

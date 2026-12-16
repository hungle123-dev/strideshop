import { ChevronLeft, ChevronRight } from 'lucide-react';
import Link from 'next/link';
import { t } from '@/shared/i18n';
import { cn } from '@/shared/lib/utils';
import { pageWindow } from '@/shared/lib/pagination';

/** Phân trang bằng link `?page=` (đếm từ 1 như API): chia sẻ link và back/forward đều đúng. */
export function Pagination({
  current,
  total,
  hrefFor,
}: {
  current: number;
  total: number;
  hrefFor: (page: number) => string;
}) {
  if (total <= 1) return null;
  const item = 'inline-flex size-11 items-center justify-center rounded-full text-sm font-medium';
  return (
    <nav aria-label={t.pagination.label} className="mt-10 flex items-center justify-center gap-1">
      {current > 1 ? (
        <Link
          href={hrefFor(current - 1)}
          className={cn(item, 'hover:bg-muted')}
          aria-label={t.pagination.previousPage}
        >
          <ChevronLeft className="size-4" />
        </Link>
      ) : (
        <span className={cn(item, 'opacity-30')} aria-hidden>
          <ChevronLeft className="size-4" />
        </span>
      )}
      {pageWindow(current, total).map((p, i) =>
        p === null ? (
          <span key={`gap-${i}`} className={item} aria-hidden>
            …
          </span>
        ) : (
          <Link
            key={p}
            href={hrefFor(p)}
            aria-label={t.pagination.page(p)}
            aria-current={p === current ? 'page' : undefined}
            className={cn(item, p === current ? 'bg-foreground text-background' : 'hover:bg-muted')}
          >
            {p}
          </Link>
        ),
      )}
      {current < total ? (
        <Link
          href={hrefFor(current + 1)}
          className={cn(item, 'hover:bg-muted')}
          aria-label={t.pagination.nextPage}
        >
          <ChevronRight className="size-4" />
        </Link>
      ) : (
        <span className={cn(item, 'opacity-30')} aria-hidden>
          <ChevronRight className="size-4" />
        </span>
      )}
    </nav>
  );
}

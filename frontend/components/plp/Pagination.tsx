import { ChevronLeft, ChevronRight } from 'lucide-react';
import Link from 'next/link';
import { cn } from '@/lib/utils';

/** Các số trang quanh trang hiện tại, luôn có trang đầu và cuối; `null` là dấu "…". */
export function pageWindow(current: number, total: number, radius = 1): (number | null)[] {
  const pages: (number | null)[] = [];
  for (let p = 1; p <= total; p++) {
    if (p === 1 || p === total || Math.abs(p - current) <= radius) {
      pages.push(p);
    } else if (pages.at(-1) !== null) {
      pages.push(null);
    }
  }
  return pages;
}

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
  const item = 'inline-flex size-10 items-center justify-center rounded-md';
  return (
    <nav aria-label="Phân trang" className="mt-10 flex items-center justify-center gap-1">
      {current > 1 ? (
        <Link
          href={hrefFor(current - 1)}
          className={cn(item, 'hover:bg-muted')}
          aria-label="Trang trước"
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
            aria-label={`Trang ${p}`}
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
          aria-label="Trang sau"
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

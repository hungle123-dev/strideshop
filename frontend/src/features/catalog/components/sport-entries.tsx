import { ArrowUpRight } from 'lucide-react';
import Link from 'next/link';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { SPORT_ENTRIES } from '../lib/navigation-config';

/** Lối vào theo môn (giày nam): khách thấy ngay shop bán những gì mà không phải mở menu. */
export function SportEntries() {
  return (
    <section aria-labelledby="sports" className="shell pt-12 md:pt-16">
      <h2 id="sports" className="section-title">
        {t.home.sportsTitle}
      </h2>
      <ul className="mt-6 grid grid-cols-2 gap-2 sm:grid-cols-3 lg:grid-cols-6">
        {SPORT_ENTRIES.map(({ key, slug }) => (
          <li key={key}>
            <Link
              href={routes.category(slug)}
              className="flex min-h-16 items-center justify-between gap-2 border-b px-2 text-sm font-semibold transition-colors hover:bg-muted focus-visible:bg-muted"
            >
              {t.home.sports[key]}
              <ArrowUpRight aria-hidden className="size-4 shrink-0" />
            </Link>
          </li>
        ))}
      </ul>
    </section>
  );
}

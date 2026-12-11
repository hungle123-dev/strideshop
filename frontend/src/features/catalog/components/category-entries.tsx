import { ArrowRight } from 'lucide-react';
import Link from 'next/link';
import { connection } from 'next/server';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { cn } from '@/shared/lib/utils';
import { getCategoryTree } from '../api/catalog.server';
import { findCategory } from '../lib/category-tree';
import { CATEGORY_ENTRIES } from '../lib/navigation-config';

/**
 * Ba lối vào Nam/Nữ/Trẻ em. Tên lấy từ cây danh mục (không viết cứng); API lỗi thì dùng slug.
 * Lấy khi có request (`connection`) để build không cần backend.
 */
export async function CategoryEntries() {
  await connection();
  const tree = await getCategoryTree().catch(() => []);
  return (
    <section aria-labelledby="entries" className="mx-auto max-w-7xl px-4 py-12">
      <h2 id="entries" className="sr-only">
        {t.home.entriesTitle}
      </h2>
      <ul className="grid gap-3 sm:grid-cols-3">
        {CATEGORY_ENTRIES.map((entry) => (
          <li key={entry.slug}>
            <Link
              href={routes.category(entry.slug)}
              className={cn('group flex aspect-[4/3] flex-col justify-end p-6', entry.tone)}
            >
              <span className="font-heading text-4xl font-bold uppercase">
                {findCategory(tree, entry.slug)?.at(-1)?.name ?? entry.slug}
              </span>
              <span className="mt-1 inline-flex items-center gap-1 text-sm group-hover:underline">
                {t.home.seeAll} <ArrowRight className="size-4" />
              </span>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  );
}

export function CategoryEntriesSkeleton() {
  return (
    <div className="mx-auto grid max-w-7xl gap-3 px-4 py-12 sm:grid-cols-3" aria-busy="true">
      {CATEGORY_ENTRIES.map((entry) => (
        <div key={entry.slug} className={cn('aspect-[4/3]', entry.tone)} />
      ))}
    </div>
  );
}

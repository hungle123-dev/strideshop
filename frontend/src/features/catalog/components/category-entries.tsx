import { ArrowRight } from 'lucide-react';
import Image from 'next/image';
import Link from 'next/link';
import { connection } from 'next/server';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { getCategoryTree } from '../api/catalog.server';
import { findCategory } from '../lib/category-tree';
import { CATEGORY_ENTRIES } from '../lib/navigation-config';

const TILE =
  'group relative flex h-56 flex-col overflow-hidden rounded-2xl bg-muted p-6 sm:aspect-[4/5] sm:h-auto lg:aspect-square lg:p-8';

/**
 * Ba lối vào Nam/Nữ/Trẻ em. Tên lấy từ cây danh mục (không viết cứng); API lỗi thì dùng slug.
 * Lấy khi có request (`connection`) để build không cần backend.
 */
export async function CategoryEntries() {
  await connection();
  const tree = await getCategoryTree().catch(() => []);
  return (
    <section aria-labelledby="entries" className="shell pt-16">
      <h2 id="entries" className="sr-only">
        {t.home.entriesTitle}
      </h2>
      <ul className="grid gap-4 sm:grid-cols-3">
        {CATEGORY_ENTRIES.map((entry) => (
          <li key={entry.slug}>
            <Link href={routes.category(entry.slug)} className={TILE}>
              <span className="relative z-10 section-title">
                {findCategory(tree, entry.slug)?.at(-1)?.name ?? entry.slug}
              </span>
              <span className="relative z-10 mt-1 inline-flex items-center gap-1.5 text-sm text-muted-foreground group-hover:underline">
                {t.home.seeAll} <ArrowRight className="size-4" />
              </span>
              <Image
                src={`/home/${entry.slug}.svg`}
                alt=""
                width={400}
                height={400}
                className="absolute -right-8 -bottom-12 w-3/5 transition-transform duration-500 ease-out group-hover:-translate-x-2 group-hover:scale-105 sm:-bottom-8 sm:w-full"
              />
            </Link>
          </li>
        ))}
      </ul>
    </section>
  );
}

export function CategoryEntriesSkeleton() {
  return (
    <div className="shell grid gap-4 pt-16 sm:grid-cols-3" aria-busy="true">
      {CATEGORY_ENTRIES.map((entry) => (
        <div key={entry.slug} className={TILE} />
      ))}
    </div>
  );
}

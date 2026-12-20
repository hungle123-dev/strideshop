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
  'group relative flex aspect-[5/4] flex-col justify-end overflow-hidden bg-muted p-6 text-white after:absolute after:inset-0 after:bg-linear-to-t after:from-black/75 after:to-transparent after:to-60% sm:aspect-[4/5] lg:p-8';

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
              <span className="relative z-10 mt-1 inline-flex items-center gap-1.5 text-sm group-hover:underline">
                {t.home.seeAll} <ArrowRight className="size-4" />
              </span>
              <Image
                src={`/home/${entry.slug}.webp`}
                alt=""
                fill
                sizes="(min-width: 640px) 31vw, 100vw"
                className="object-cover object-[center_24%] transition-transform duration-500 motion-safe:group-hover:scale-105"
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

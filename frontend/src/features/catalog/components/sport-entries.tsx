import Image from 'next/image';
import Link from 'next/link';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { SPORT_ENTRIES } from '../lib/navigation-config';

/** Lối vào theo môn (giày nam): khách thấy ngay shop bán những gì mà không phải mở menu. */
export function SportEntries() {
  return (
    <section aria-labelledby="sports" className="shell pt-24">
      <h2 id="sports" className="section-title">
        {t.home.sportsTitle}
      </h2>
      <ul className="mt-6 grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-6">
        {SPORT_ENTRIES.map(({ key, slug }) => (
          <li key={key}>
            <Link href={routes.category(slug)} className="group block text-center">
              <Image
                src={`/home/${key}.svg`}
                alt=""
                width={240}
                height={240}
                className="w-full rounded-2xl bg-muted p-4 transition-colors group-hover:bg-border"
              />
              <span className="mt-3 block text-sm font-medium underline-offset-4 group-hover:underline">
                {t.home.sports[key]}
              </span>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  );
}

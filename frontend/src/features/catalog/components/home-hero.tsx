import { ArrowRight } from 'lucide-react';
import Link from 'next/link';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { HERO_CATEGORY } from '../lib/navigation-config';

export function HomeHero() {
  return (
    <section className="bg-neutral-950 text-white">
      <div className="mx-auto flex max-w-7xl flex-col items-start gap-6 px-4 py-20 sm:py-28">
        <p className="text-sm font-semibold tracking-widest text-brand uppercase">
          {t.home.heroEyebrow}
        </p>
        <h1 className="max-w-3xl font-heading text-5xl leading-none font-bold uppercase sm:text-7xl">
          {t.home.heroTitle}
        </h1>
        <p className="max-w-xl text-neutral-300">{t.home.heroText}</p>
        <Link
          href={routes.category(HERO_CATEGORY)}
          className="inline-flex h-12 items-center gap-2 bg-white px-6 font-semibold text-neutral-950 hover:bg-neutral-200"
        >
          {t.home.heroCta} <ArrowRight className="size-4" />
        </Link>
      </div>
    </section>
  );
}

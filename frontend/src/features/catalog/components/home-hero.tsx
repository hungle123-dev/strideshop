import Image from 'next/image';
import Link from 'next/link';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { Button } from '@/shared/ui/button';
import { HERO_CATEGORY } from '../lib/navigation-config';

export function HomeHero() {
  return (
    <section className="relative isolate bg-ink text-white">
      <Image
        src="/home/track.webp"
        alt=""
        fill
        preload
        fetchPriority="high"
        sizes="100vw"
        className="-z-20 object-cover object-[83%_center] lg:object-center"
      />
      <div className="absolute inset-0 -z-10 bg-linear-to-b from-black/75 via-black/35 to-transparent sm:bg-linear-to-r sm:via-black/25" />
      <div className="shell flex min-h-[clamp(28rem,60svh,38rem)] flex-col items-start py-10 sm:justify-end lg:min-h-[clamp(30rem,36vw,45rem)] lg:py-14">
        <h1 className="text-[2.5rem] leading-[1.16] font-bold tracking-[-0.045em] sm:text-6xl xl:text-[5rem]">
          {t.home.heroTitle} <span className="block">{t.home.heroTitleSecond}</span>
        </h1>
        <div className="mt-6 flex flex-wrap items-center gap-5">
          <Button asChild size="lg" className="bg-white px-5 text-sm text-ink hover:bg-muted">
            <Link href={routes.category(HERO_CATEGORY)}>{t.home.heroCta}</Link>
          </Button>
          <a
            className="inline-flex min-h-12 items-center text-sm font-semibold underline underline-offset-4"
            href="#new-arrivals"
          >
            {t.home.heroSecondary}
          </a>
        </div>
      </div>
    </section>
  );
}

import Image from 'next/image';
import Link from 'next/link';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { Button } from '@/shared/ui/button';
import { HERO_CATEGORY } from '../lib/navigation-config';

/** Banner: một thông điệp, một nút chính. Đôi giày là trang trí, trình đọc màn hình bỏ qua. */
export function HomeHero() {
  return (
    <section className="overflow-hidden bg-muted">
      <div className="shell grid items-center lg:min-h-[40rem] lg:grid-cols-[1.15fr_1fr]">
        <div className="relative z-10 pt-8 sm:pt-20 lg:py-24">
          <h1 className="text-5xl leading-[1.15] font-medium tracking-[-0.035em] sm:text-6xl sm:leading-[1.15] xl:text-7xl xl:leading-[1.15]">
            {t.home.heroTitle}{' '}
            <span className="block text-muted-foreground">{t.home.heroTitleSecond}</span>
          </h1>
          <p className="mt-3 max-w-md text-lg text-muted-foreground sm:mt-6">{t.home.heroText}</p>
          <div className="mt-5 flex flex-wrap gap-3 sm:mt-9">
            <Button asChild size="lg">
              <Link href={routes.category(HERO_CATEGORY)}>{t.home.heroCta}</Link>
            </Button>
            <Button asChild size="lg" variant="outline">
              <a href="#new-arrivals">{t.home.heroSecondary}</a>
            </Button>
          </div>
        </div>
        <div className="relative -mt-6 aspect-square w-full max-w-xl justify-self-center sm:-mt-16 lg:mt-0 lg:max-w-none lg:scale-125">
          <Image
            src="/home/hero.svg"
            alt=""
            fill
            preload
            fetchPriority="high"
            sizes="(min-width: 1024px) 50vw, 100vw"
            className="animate-float"
          />
        </div>
      </div>
    </section>
  );
}

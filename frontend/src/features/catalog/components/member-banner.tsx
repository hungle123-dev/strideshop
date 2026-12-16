import Link from 'next/link';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';

/** Khối tối duy nhất của trang chủ, để mắt dừng lại giữa các dải sản phẩm. */
export function MemberBanner() {
  return (
    <section className="shell pt-24">
      <div className="rounded-3xl bg-ink px-6 py-14 text-ink-foreground sm:px-14 sm:py-20">
        <h2 className="max-w-3xl text-3xl leading-[1.2] font-medium tracking-tight text-balance sm:text-5xl sm:leading-[1.2]">
          {t.home.memberTitle}. <span className="text-ink-muted">{t.home.memberText}</span>
        </h2>
        <Button asChild size="lg" className="mt-10 bg-background text-foreground hover:bg-border">
          <Link href={routes.register}>{t.home.memberCta}</Link>
        </Button>
      </div>
    </section>
  );
}

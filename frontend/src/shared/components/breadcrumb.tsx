import Link from 'next/link';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { siteUrl } from '@/shared/lib/site';
import { breadcrumbJsonLd } from '@/shared/lib/structured-data';
import { JsonLd } from './json-ld';

export interface BreadcrumbItem {
  label: string;
  href: string;
}

/**
 * Breadcrumb (docs/07 §4): luôn bắt đầu bằng "Trang chủ"; in kèm JSON-LD `BreadcrumbList` (NFR-SEO-01).
 * `current` là trang đang xem: có trong JSON-LD nhưng không hiện thành link.
 */
export function Breadcrumb({
  items,
  current,
}: {
  items: BreadcrumbItem[];
  current?: BreadcrumbItem;
}) {
  return (
    <>
      <JsonLd data={breadcrumbJsonLd(siteUrl(), current ? [...items, current] : items)} />
      <nav aria-label={t.site.breadcrumb} className="text-sm text-muted-foreground">
        <ol className="flex flex-wrap gap-1">
          <li>
            <Link href={routes.home} className="hover:underline">
              {t.site.home}
            </Link>
          </li>
          {items.map((item) => (
            <li key={item.href} className="before:mr-1 before:content-['/']">
              <Link href={item.href} className="hover:underline">
                {item.label}
              </Link>
            </li>
          ))}
        </ol>
      </nav>
    </>
  );
}

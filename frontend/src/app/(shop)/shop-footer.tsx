import Link from 'next/link';
import { Logo } from '@/shared/components/logo';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';

const f = t.site.footer;

const COLUMNS = [
  {
    title: f.shop,
    links: [
      { label: f.men, href: routes.category('men') },
      { label: f.women, href: routes.category('women') },
      { label: f.kids, href: routes.category('kids') },
    ],
  },
  {
    title: f.account,
    links: [
      { label: f.orders, href: routes.orders },
      { label: f.addresses, href: routes.addresses },
    ],
  },
];

/** Chân trang: chỉ link tới trang đã có, không để link chết. */
export function ShopFooter() {
  return (
    <footer className="mt-24 border-t">
      <div className="shell grid gap-10 py-14 sm:grid-cols-2 lg:grid-cols-[2fr_1fr_1fr_1.5fr]">
        <div className="space-y-4">
          <Logo href={routes.home} />
          <p className="max-w-xs text-sm text-muted-foreground">{t.site.description}</p>
        </div>
        {COLUMNS.map((column) => (
          <nav key={column.title} aria-label={column.title}>
            <h2 className="text-sm font-medium">{column.title}</h2>
            <ul className="mt-3 text-sm text-muted-foreground">
              {column.links.map((link) => (
                <li key={link.href}>
                  <Link
                    href={link.href}
                    className="inline-block py-1.5 hover:text-foreground hover:underline"
                  >
                    {link.label}
                  </Link>
                </li>
              ))}
            </ul>
          </nav>
        ))}
        <div>
          <h2 className="text-sm font-medium">{f.payment}</h2>
          <ul className="mt-3 space-y-3 text-sm text-muted-foreground">
            <li>{t.checkout.payment.COD}</li>
            <li>{t.checkout.payment.CARD}</li>
            <li>{f.shipping}</li>
          </ul>
        </div>
      </div>
      <div className="border-t">
        <div className="shell flex flex-col gap-1 py-5 text-xs text-muted-foreground sm:flex-row sm:justify-between">
          <p>{t.site.footerNote}</p>
          <p>{t.site.footerDisclaimer}</p>
        </div>
      </div>
    </footer>
  );
}

import Link from 'next/link';
import { Logo } from '@/shared/components/logo';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { shippingTerms } from '@/shared/lib/shipping-policy.server';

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
      { label: f.orderLookup, href: routes.orderLookup },
      { label: f.orders, href: routes.orders },
      { label: f.addresses, href: routes.addresses },
    ],
  },
];

/**
 * Chân trang: chỉ link tới trang đã có, không để link chết. Có chỗ liên hệ (REV-07, U-8): nhiều câu
 * của shop bảo khách "liên hệ cửa hàng". Phí giao hàng lấy từ server (U-12).
 */
export async function ShopFooter() {
  const terms = await shippingTerms();
  return (
    <footer className="mt-6 bg-ink text-ink-foreground">
      <div className="shell grid gap-10 py-14 sm:grid-cols-2 lg:grid-cols-[2fr_1fr_1fr_1.5fr]">
        <div className="space-y-4">
          <Logo href={routes.home} />
          <p className="max-w-xs text-sm text-ink-muted">{t.site.description}</p>
        </div>
        {COLUMNS.map((column) => (
          <nav key={column.title} aria-label={column.title}>
            <h2 className="text-sm font-medium">{column.title}</h2>
            <ul className="mt-3 text-sm text-ink-muted">
              {column.links.map((link) => (
                <li key={link.href}>
                  <Link
                    prefetch={false}
                    href={link.href}
                    className="inline-block py-1.5 hover:text-white hover:underline"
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
          <ul className="mt-3 space-y-3 text-sm text-ink-muted">
            <li>{t.checkout.payment.COD}</li>
            <li>{t.checkout.payment.CARD}</li>
            <li>{f.shipping(terms?.fee ?? null)}</li>
          </ul>
          <h2 className="mt-6 text-sm font-medium">{f.support}</h2>
          <p className="mt-3 text-sm text-ink-muted">
            <a href={`mailto:${f.supportEmail}`} className="underline underline-offset-4">
              {f.supportEmail}
            </a>
          </p>
          <p className="mt-1 text-xs text-ink-muted">{f.supportNote}</p>
        </div>
      </div>
      <div className="border-t border-white/20">
        <div className="shell flex flex-col gap-1 py-5 text-xs text-ink-muted sm:flex-row sm:justify-between">
          <p>{t.site.footerNote}</p>
          <p>{t.site.footerDisclaimer}</p>
        </div>
      </div>
    </footer>
  );
}

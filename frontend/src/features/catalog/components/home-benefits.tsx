import { Banknote, PackageSearch, Truck, Undo2 } from 'lucide-react';
import { t } from '@/shared/i18n';
import { shippingTerms } from '@/shared/lib/shipping-policy.server';

const b = t.home.benefits;

/**
 * Bốn điều shop đang làm thật; không hứa thứ chưa có (đổi trả, quà tặng). Mức miễn phí giao hàng
 * lấy từ server (REV-07, U-12).
 */
export async function HomeBenefits() {
  const terms = await shippingTerms();
  const BENEFITS = [
    { icon: Truck, title: b.shipping.title, text: b.shipping.text(terms?.freeFrom ?? null) },
    { icon: Banknote, ...b.payment },
    { icon: PackageSearch, ...b.tracking },
    { icon: Undo2, ...b.cancel },
  ];
  return (
    <section aria-label={t.home.benefitsTitle} className="border-b">
      <ul className="shell grid grid-cols-2 gap-x-4 gap-y-6 py-8 lg:grid-cols-4">
        {BENEFITS.map(({ icon: Icon, title, text }) => (
          <li key={title} className="flex flex-col gap-2 sm:flex-row sm:gap-3">
            <Icon aria-hidden className="size-6 shrink-0 text-foreground" strokeWidth={1.75} />
            <div>
              <p className="text-sm font-medium">{title}</p>
              <p className="mt-0.5 text-sm text-muted-foreground">{text}</p>
            </div>
          </li>
        ))}
      </ul>
    </section>
  );
}

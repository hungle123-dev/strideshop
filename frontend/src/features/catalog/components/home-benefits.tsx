import { Banknote, PackageSearch, Truck, Undo2 } from 'lucide-react';
import { t } from '@/shared/i18n';

const BENEFITS = [
  { icon: Truck, ...t.home.benefits.shipping },
  { icon: Banknote, ...t.home.benefits.payment },
  { icon: PackageSearch, ...t.home.benefits.tracking },
  { icon: Undo2, ...t.home.benefits.cancel },
];

/** Bốn điều shop đang làm thật; không hứa thứ chưa có (đổi trả, quà tặng). */
export function HomeBenefits() {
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

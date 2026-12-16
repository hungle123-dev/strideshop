import { t } from '@/shared/i18n';

const s = t.staff.overview;
const GUIDES = [
  { title: s.orderGuide, steps: s.orderGuideSteps },
  { title: s.productGuide, steps: s.productGuideSteps },
];

/** Hai việc chính của khu quản trị, viết theo đúng tên nút để người mới làm theo được. */
export function StaffGuide() {
  return (
    <section aria-labelledby="guide" className="space-y-4">
      <h2 id="guide" className="text-lg font-semibold">
        {s.guide}
      </h2>
      <div className="grid gap-4 lg:grid-cols-2">
        {GUIDES.map(({ title, steps }) => (
          <div key={title} className="panel">
            <h3 className="font-semibold">{title}</h3>
            <ol className="mt-3 space-y-3 text-sm">
              {steps.map((step, i) => (
                <li key={step} className="flex gap-3">
                  <span
                    aria-hidden
                    className="flex size-6 shrink-0 items-center justify-center rounded-full bg-muted text-xs font-semibold"
                  >
                    {i + 1}
                  </span>
                  <span className="pt-0.5">{step}</span>
                </li>
              ))}
            </ol>
          </div>
        ))}
      </div>
    </section>
  );
}

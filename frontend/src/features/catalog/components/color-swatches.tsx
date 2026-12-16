import Image from 'next/image';
import Link from 'next/link';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { cn } from '@/shared/lib/utils';
import type { ColorwaySummary } from '../lib/types';

/**
 * Các colorway của sản phẩm (OBS-15): mỗi màu là một link tới PDP của màu đó. `next/link` điều
 * hướng phía client nên đổi màu không tải lại cả trang; header, giỏ giữ nguyên.
 */
export function ColorSwatches({
  slug,
  current,
  others,
}: {
  slug: string;
  current: ColorwaySummary;
  others: ColorwaySummary[];
}) {
  const all = [current, ...others].sort((a, b) => a.code.localeCompare(b.code));
  return (
    <div>
      <p className="text-sm">
        {t.productDetail.color} <span className="font-medium">{current.colorName}</span>
      </p>
      <ul className="mt-2 flex flex-wrap gap-2">
        {all.map((c) => {
          const selected = c.code === current.code;
          return (
            <li key={c.code}>
              <Link
                href={routes.product(slug, c.code)}
                scroll={false}
                aria-label={c.colorName}
                aria-current={selected ? 'true' : undefined}
                className={cn(
                  'relative block size-18 overflow-hidden rounded-xl border bg-muted',
                  selected ? 'border-foreground ring-1 ring-foreground' : 'hover:border-foreground',
                )}
              >
                {c.imageUrl && <Image src={c.imageUrl} alt="" fill sizes="64px" />}
              </Link>
            </li>
          );
        })}
      </ul>
    </div>
  );
}

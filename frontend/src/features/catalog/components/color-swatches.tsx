'use client';

import Image from 'next/image';
import Link from 'next/link';
import { useSearchParams } from 'next/navigation';
import { Suspense } from 'react';
import { routes, withQuery } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { cn } from '@/shared/lib/utils';
import { SIZE_PARAM } from './purchase-panel';
import type { ColorwaySummary } from '../lib/types';

/**
 * Các colorway của sản phẩm (OBS-15): mỗi màu là một link tới PDP của màu đó. `next/link` điều
 * hướng phía client nên đổi màu không tải lại cả trang; header, giỏ giữ nguyên. Link mang theo size
 * đang chọn (REV-07, U-13): khách đổi màu không phải chọn lại size.
 */
interface SwatchesProps {
  slug: string;
  current: ColorwaySummary;
  others: ColorwaySummary[];
}

/**
 * Đọc URL trong `Suspense` riêng: trang vẫn được dựng sẵn đầy đủ ở server (link chưa mang size), chỉ
 * link được cập nhật khi trình duyệt chạy.
 */
export function ColorSwatches(props: SwatchesProps) {
  return (
    <Suspense fallback={<SwatchList {...props} size={null} />}>
      <SwatchesWithSize {...props} />
    </Suspense>
  );
}

function SwatchesWithSize(props: SwatchesProps) {
  return <SwatchList {...props} size={useSearchParams().get(SIZE_PARAM)} />;
}

function SwatchList({ slug, current, others, size }: SwatchesProps & { size: string | null }) {
  const all = [current, ...others].sort((a, b) => a.code.localeCompare(b.code));
  const hrefOf = (code: string) =>
    size
      ? withQuery(routes.product(slug, code), new URLSearchParams({ [SIZE_PARAM]: size }))
      : routes.product(slug, code);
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
                href={hrefOf(c.code)}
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

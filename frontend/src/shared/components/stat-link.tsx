import { ArrowUpRight } from 'lucide-react';
import Link from 'next/link';

/** Một con số ở trang tổng quan, bấm vào ra đúng danh sách đã lọc. `null`: chưa có số. */
export function StatLink({
  href,
  label,
  value,
  hint,
}: {
  href: string;
  label: string;
  value: number | null;
  hint?: string;
}) {
  return (
    <Link
      href={href}
      className="group flex min-w-0 flex-col border-t py-4 transition-colors hover:bg-muted"
    >
      <span className="flex items-start justify-between gap-2 text-sm font-medium">
        {label}
        <ArrowUpRight
          aria-hidden
          className="size-4 shrink-0 text-muted-foreground group-hover:text-foreground"
        />
      </span>
      <span className="mt-auto pt-3 text-3xl font-bold tracking-tight tabular-nums lg:text-3xl">
        {value === null ? '—' : value.toLocaleString('vi-VN')}
      </span>
      {hint && <span className="mt-1 text-sm text-muted-foreground">{hint}</span>}
    </Link>
  );
}

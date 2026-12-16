import Link from 'next/link';
import { cn } from '@/shared/lib/utils';

export function Logo({ href, className }: { href: string; className?: string }) {
  return (
    <Link
      href={href}
      className={cn(
        'inline-flex shrink-0 items-center gap-2 text-xl font-semibold tracking-tight',
        className,
      )}
    >
      <svg viewBox="0 0 28 20" aria-hidden className="h-4 w-auto fill-current">
        <path d="M8 0h20l-3 5H5zM5 7.5h17l-3 5H2zM2 15h12l-3 5H-1z" />
      </svg>
      StrideShop
    </Link>
  );
}

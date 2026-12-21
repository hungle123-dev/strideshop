import Link from 'next/link';
import { cn } from '@/shared/lib/utils';

export function Logo({ href, className }: { href: string; className?: string }) {
  return (
    <Link
      prefetch={false}
      href={href}
      className={cn(
        'inline-flex shrink-0 items-center text-2xl font-bold tracking-[-0.06em]',
        className,
      )}
    >
      StrideShop
    </Link>
  );
}

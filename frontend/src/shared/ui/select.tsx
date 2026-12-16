import { ChevronDown } from 'lucide-react';
import { cn } from '@/shared/lib/utils';

/** Ô chọn: `<select>` gốc của trình duyệt (bàn phím, điện thoại dùng được sẵn), vẽ giống `Input`. */
export function Select({ className, ...props }: React.ComponentProps<'select'>) {
  return (
    <span className={cn('relative block', className)}>
      <select
        data-slot="select"
        className="h-11 w-full appearance-none rounded-lg border border-input bg-background pr-9 pl-3.5 text-base outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 disabled:opacity-50 aria-invalid:border-destructive aria-invalid:ring-3 aria-invalid:ring-destructive/20 md:text-sm admin:h-10"
        {...props}
      />
      <ChevronDown
        aria-hidden
        className="pointer-events-none absolute top-1/2 right-3 size-4 -translate-y-1/2 text-muted-foreground"
      />
    </span>
  );
}

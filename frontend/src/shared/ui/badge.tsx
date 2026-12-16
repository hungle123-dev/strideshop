import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from '@/shared/lib/utils';

/** Nhãn nhỏ có chấm màu cho trạng thái. Màu chỉ phụ thêm: chữ luôn nói đủ trạng thái. */
const badgeVariants = cva(
  'inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-left text-xs font-medium before:size-1.5 before:shrink-0 before:rounded-full before:bg-current',
  {
    variants: {
      tone: {
        neutral: 'bg-neutral-100 text-neutral-700',
        waiting: 'bg-amber-100 text-amber-900',
        ready: 'bg-sky-100 text-sky-900',
        working: 'bg-violet-100 text-violet-900',
        moving: 'bg-indigo-100 text-indigo-900',
        done: 'bg-emerald-100 text-emerald-900',
        stopped: 'bg-rose-100 text-rose-900',
      },
    },
    defaultVariants: { tone: 'neutral' },
  },
);

export type BadgeTone = NonNullable<VariantProps<typeof badgeVariants>['tone']>;

export function Badge({
  tone,
  className,
  ...props
}: React.ComponentProps<'span'> & { tone?: BadgeTone }) {
  return <span className={cn(badgeVariants({ tone }), className)} {...props} />;
}

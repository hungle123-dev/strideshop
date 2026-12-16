import * as React from 'react';
import { cn } from '@/shared/lib/utils';

/**
 * Ô nhập (shadcn/ui). `aria-invalid` tô viền đỏ khi field lỗi. Ẩn `::-ms-reveal`: Edge tự thêm nút
 * hiện mật khẩu, đứng cạnh nút của mình thành hai con mắt.
 */
function Input({ className, type, ...props }: React.ComponentProps<'input'>) {
  return (
    <input
      type={type}
      data-slot="input"
      className={cn(
        'h-11 w-full min-w-0 rounded-lg border border-input bg-background px-3.5 py-1 text-base transition-colors outline-none placeholder:text-muted-foreground focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 disabled:pointer-events-none disabled:opacity-50 aria-invalid:border-destructive aria-invalid:ring-3 aria-invalid:ring-destructive/20 md:text-sm admin:h-10 [&::-ms-reveal]:hidden',
        className,
      )}
      {...props}
    />
  );
}

export { Input };

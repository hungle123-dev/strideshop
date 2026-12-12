'use client';

import { useFormContext } from 'react-hook-form';
import { Input } from '@/shared/ui/input';
import { Label } from '@/shared/ui/label';
import type { CheckoutValues } from '../lib/checkout-schema';

/** Một ô nhập của form checkout: nhãn, ô, gợi ý, lỗi đọc được bằng trình đọc màn hình. */
export function TextField({
  name,
  label,
  hint,
  ...input
}: {
  name: keyof CheckoutValues;
  label: string;
  hint?: string;
} & Omit<React.ComponentProps<'input'>, 'name'>) {
  const {
    register,
    formState: { errors },
  } = useFormContext<CheckoutValues>();
  const error = errors[name]?.message;
  const id = `checkout-${name}`;
  const describedBy = [hint && `${id}-hint`, error && `${id}-error`].filter(Boolean).join(' ');

  return (
    <div className="space-y-1.5">
      <Label htmlFor={id}>{label}</Label>
      <Input
        id={id}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy || undefined}
        {...input}
        {...register(name)}
      />
      {hint && (
        <p id={`${id}-hint`} className="text-xs text-muted-foreground">
          {hint}
        </p>
      )}
      {error && (
        <p id={`${id}-error`} className="text-sm text-destructive">
          {error}
        </p>
      )}
    </div>
  );
}

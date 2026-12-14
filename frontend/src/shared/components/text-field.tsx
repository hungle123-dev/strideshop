'use client';

import { useFormContext } from 'react-hook-form';
import { Input } from '@/shared/ui/input';
import { Label } from '@/shared/ui/label';

/**
 * Một ô nhập trong form React Hook Form: nhãn, ô, gợi ý, lỗi đọc được bằng trình đọc màn hình.
 * Có lỗi thì lỗi thay chỗ gợi ý. `action` là nút nằm trong ô, bên phải. `deps`: ô này đổi thì kiểm lại cả các ô đó.
 *
 * `form` là tiền tố của id: Next giữ trang cũ (ẩn) trong DOM, hai form có ô cùng tên sẽ trùng id.
 */
export function TextField({
  form,
  name,
  label,
  hint,
  action,
  deps,
  ...input
}: {
  form: string;
  name: string;
  label: string;
  hint?: string;
  action?: React.ReactNode;
  deps?: string[];
} & Omit<React.ComponentProps<'input'>, 'name' | 'form'>) {
  const {
    register,
    formState: { errors },
  } = useFormContext();
  const message = errors[name]?.message;
  const error = typeof message === 'string' ? message : undefined;
  const id = `${form}-${name}`;
  const describedBy = error ? `${id}-error` : hint && `${id}-hint`;

  return (
    <div className="space-y-1.5">
      <Label htmlFor={id}>{label}</Label>
      <div className="relative">
        <Input
          id={id}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          className={action ? 'pr-10' : undefined}
          {...input}
          {...register(name, { deps })}
        />
        {action && <div className="absolute inset-y-0 right-0 flex items-center">{action}</div>}
      </div>
      {hint && !error && (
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

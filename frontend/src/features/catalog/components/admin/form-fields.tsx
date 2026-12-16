'use client';

import { useFormContext } from 'react-hook-form';
import { Label } from '@/shared/ui/label';
import { Select } from '@/shared/ui/select';
import { adminErrorMessage } from '../../lib/admin-errors';
import { t } from '@/shared/i18n';

/** Ô nhập của form admin mà `TextField` dùng chung không có: select, textarea, nhóm checkbox. */
const TEXTAREA =
  'w-full rounded-lg border border-input bg-background px-2.5 text-base outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 aria-invalid:border-destructive aria-invalid:ring-3 aria-invalid:ring-destructive/20 disabled:opacity-50 md:text-sm';

type Option = { value: string; label: string };
type FieldProps = { form: string; name: string; label: string };

function useFieldError(name: string): string | undefined {
  const { errors } = useFormContext().formState;
  const message = errors[name]?.message;
  return typeof message === 'string' ? message : undefined;
}

function Message({ id, error, hint }: { id: string; error?: string; hint?: string }) {
  if (error) {
    return (
      <p id={id} className="text-sm text-destructive">
        {error}
      </p>
    );
  }
  return hint ? (
    <p id={id} className="text-xs text-muted-foreground">
      {hint}
    </p>
  ) : null;
}

export function SelectField({
  form,
  name,
  label,
  hint,
  options,
}: FieldProps & { hint?: string; options: Option[] }) {
  const { register } = useFormContext();
  const error = useFieldError(name);
  const id = `${form}-${name}`;
  return (
    <div className="space-y-1.5">
      <Label htmlFor={id}>{label}</Label>
      <Select
        id={id}
        aria-invalid={error ? true : undefined}
        aria-describedby={error || hint ? `${id}-note` : undefined}
        {...register(name)}
      >
        {options.map(({ value, label: text }) => (
          <option key={value} value={value}>
            {text}
          </option>
        ))}
      </Select>
      <Message id={`${id}-note`} error={error} hint={hint} />
    </div>
  );
}

export function TextareaField({ form, name, label }: FieldProps) {
  const { register } = useFormContext();
  const error = useFieldError(name);
  const id = `${form}-${name}`;
  return (
    <div className="space-y-1.5">
      <Label htmlFor={id}>{label}</Label>
      <textarea
        id={id}
        rows={5}
        className={`${TEXTAREA} py-2`}
        aria-invalid={error ? true : undefined}
        aria-describedby={error && `${id}-note`}
        {...register(name)}
      />
      <Message id={`${id}-note`} error={error} />
    </div>
  );
}

/** Chọn nhiều; giá trị trong form là mảng. */
export function CheckboxGroup({
  form,
  name,
  label,
  hint,
  options,
}: FieldProps & { hint?: string; options: Option[] }) {
  const { register } = useFormContext();
  const error = useFieldError(name);
  const id = `${form}-${name}`;
  return (
    <fieldset className="space-y-1.5" aria-describedby={error || hint ? `${id}-note` : undefined}>
      <legend className="text-sm font-medium">{label}</legend>
      <div className="flex flex-wrap gap-x-4 gap-y-2">
        {options.map(({ value, label: text }) => (
          <label key={value} className="flex items-center gap-2 text-sm">
            <input type="checkbox" value={value} className="size-4" {...register(name)} />
            {text}
          </label>
        ))}
      </div>
      <Message id={`${id}-note`} error={error} hint={hint} />
    </fieldset>
  );
}

/**
 * Kết quả lần bấm gần nhất của một phần trong trang. Gõ tiếp thì "Đã lưu" không còn đúng nữa;
 * `warnUnsaved` thì nhắc là còn chữ chưa lưu (form sửa, không phải form tạo mới).
 */
export function Outcome({
  error,
  saved,
  warnUnsaved = false,
}: {
  error?: unknown;
  saved?: boolean;
  warnUnsaved?: boolean;
}) {
  const typing = useFormContext()?.formState.isDirty;
  if (error) {
    return (
      <p role="alert" className="text-sm text-destructive">
        {adminErrorMessage(error)}
      </p>
    );
  }
  if (warnUnsaved && typing) {
    return <p className="text-sm text-muted-foreground">{t.staff.products.unsaved}</p>;
  }
  return saved && !typing ? (
    <p role="status" className="text-sm">
      {t.staff.products.saved}
    </p>
  ) : null;
}

export function LoadError({ onRetry }: { onRetry: () => void }) {
  return (
    <div className="space-y-3">
      <p>{t.staff.products.loadError}</p>
      <button type="button" className="underline underline-offset-4" onClick={onRetry}>
        {t.staff.products.retry}
      </button>
    </div>
  );
}

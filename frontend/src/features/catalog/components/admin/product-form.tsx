'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { X } from 'lucide-react';
import { FormProvider, useFieldArray, useForm, useFormContext } from 'react-hook-form';
import { TextField } from '@/shared/components/text-field';
import { t } from '@/shared/i18n';
import { Button } from '@/shared/ui/button';
import { Input } from '@/shared/ui/input';
import { categoryOptions } from '../../lib/admin-categories';
import {
  GENDERS,
  LINES,
  MAX_ATTRIBUTES,
  productFormOf,
  productFormSchema,
  toProductRequest,
  type ProductFormValues,
} from '../../lib/admin-product-schema';
import type { AdminCategory, AdminProduct, ProductRequest } from '../../lib/types';
import { SelectField, TextareaField } from './form-fields';

const p = t.staff.products;
const FORM = 'product';

/** Thông tin chung của sản phẩm, dùng cho cả tạo mới và sửa. */
export function ProductForm({
  initial,
  categories,
  disabled,
  saving,
  submitLabel,
  onSave,
  children,
}: {
  initial: ProductFormValues;
  categories: AdminCategory[];
  disabled: boolean;
  saving: boolean;
  submitLabel: string;
  /** `keep`: gọi khi đã lưu, để các ô nhận đúng giá trị server trả về. */
  onSave: (request: ProductRequest, keep: (saved: AdminProduct) => void) => void;
  children?: React.ReactNode;
}) {
  const form = useForm({ resolver: zodResolver(productFormSchema), defaultValues: initial });
  const submit = form.handleSubmit((values) =>
    onSave(toProductRequest(values), (saved) => form.reset(productFormOf(saved))),
  );
  const choices = [
    { value: '', label: p.chooseCategory },
    ...categoryOptions(categories).map(({ id, label }) => ({ value: id, label })),
  ];

  return (
    <FormProvider {...form}>
      <form noValidate onSubmit={(event) => void submit(event)} className="max-w-3xl space-y-4">
        <TextField form={FORM} name="name" label={p.name} maxLength={150} autoComplete="off" />
        <div className="grid gap-4 md:grid-cols-3 xl:grid-cols-1 2xl:grid-cols-3">
          <SelectField form={FORM} name="categoryId" label={p.category} options={choices} />
          <SelectField
            form={FORM}
            name="line"
            label={p.line}
            options={LINES.map((value) => ({ value, label: p.lines[value] }))}
          />
          <SelectField
            form={FORM}
            name="gender"
            label={p.gender}
            options={GENDERS.map((value) => ({ value, label: p.genders[value] }))}
          />
        </div>
        <TextareaField form={FORM} name="description" label={p.description} />
        <Attributes />
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" className="size-4" {...form.register('promotionExcluded')} />
          {p.promotionExcluded}
        </label>
        <div className="flex flex-wrap items-center gap-3">
          <Button type="submit" disabled={disabled}>
            {saving ? p.saving : submitLabel}
          </Button>
          {children}
        </div>
      </form>
    </FormProvider>
  );
}

function Attributes() {
  const { control, register, formState } = useFormContext<ProductFormValues>();
  const { fields, append, remove } = useFieldArray({ control, name: 'attributes' });
  return (
    <fieldset className="space-y-2">
      <legend className="text-sm font-medium">{p.attributes}</legend>
      <p className="text-xs text-muted-foreground">{p.attributesHint}</p>
      {fields.map((field, i) => {
        const problems = formState.errors.attributes?.[i];
        const error = problems?.key?.message ?? problems?.value?.message;
        return (
          <div key={field.id}>
            <div className="flex gap-2">
              {(['key', 'value'] as const).map((part) => (
                <Input
                  key={part}
                  aria-label={`${part === 'key' ? p.attributeName : p.attributeValue} ${i + 1}`}
                  placeholder={part === 'key' ? p.attributeName : p.attributeValue}
                  maxLength={part === 'key' ? 50 : 200}
                  aria-invalid={problems?.[part] ? true : undefined}
                  aria-describedby={error ? `${FORM}-attribute-${i}` : undefined}
                  {...register(`attributes.${i}.${part}`)}
                />
              ))}
              <Button
                type="button"
                variant="ghost"
                size="icon-lg"
                aria-label={p.removeAttribute(i + 1)}
                onClick={() => remove(i)}
              >
                <X />
              </Button>
            </div>
            {error && (
              <p id={`${FORM}-attribute-${i}`} className="mt-1 text-sm text-destructive">
                {error}
              </p>
            )}
          </div>
        );
      })}
      {fields.length < MAX_ATTRIBUTES && (
        <Button
          type="button"
          variant="outline"
          size="sm"
          onClick={() => append({ key: '', value: '' })}
        >
          {p.addAttribute}
        </Button>
      )}
    </fieldset>
  );
}

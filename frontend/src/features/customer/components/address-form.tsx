'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { FormProvider, useForm } from 'react-hook-form';
import { TextField } from '@/shared/components/text-field';
import { t } from '@/shared/i18n';
import { Button } from '@/shared/ui/button';
import { addressErrorCode, useSaveAddress } from '../hooks/use-address-book';
import {
  addressFormSchema,
  emptyAddressForm,
  toAddressRequest,
  type AddressFormValues,
} from '../lib/address-schema';

const f = t.checkout.fields;
const a = t.addresses;

function Field(
  props: { name: keyof AddressFormValues } & Omit<
    React.ComponentProps<typeof TextField>,
    'form' | 'name'
  >,
) {
  return <TextField form="address" {...props} />;
}

/**
 * Thêm hoặc sửa một địa chỉ (CUS-01). Cùng ô với checkout. Địa chỉ đầu tiên luôn thành mặc định
 * nên ô "đặt làm mặc định" chỉ hiện khi đã có địa chỉ khác; địa chỉ đang mặc định thì không bỏ được
 * mặc định ở đây (đặt địa chỉ khác làm mặc định thay vì vậy).
 */
export function AddressForm({
  id,
  initial = emptyAddressForm,
  canChooseDefault,
  onDone,
}: {
  id?: string;
  initial?: AddressFormValues;
  canChooseDefault: boolean;
  onDone: () => void;
}) {
  const form = useForm<AddressFormValues>({
    resolver: zodResolver(addressFormSchema),
    defaultValues: initial,
    mode: 'onTouched',
  });
  const save = useSaveAddress();

  const submit = form.handleSubmit((values) =>
    save.mutate(
      { id, body: toAddressRequest(addressFormSchema.parse(values)) },
      { onSuccess: onDone },
    ),
  );

  return (
    <FormProvider {...form}>
      <form
        noValidate
        onSubmit={(e) => void submit(e)}
        aria-label={id ? a.editTitle : a.newTitle}
        className="space-y-4 rounded-lg border p-4"
      >
        <h2 className="font-semibold">{id ? a.editTitle : a.newTitle}</h2>
        <div className="grid gap-4 sm:grid-cols-2">
          <Field name="fullName" label={f.fullName} autoComplete="name" />
          <Field name="phone" label={f.phone} type="tel" autoComplete="tel" inputMode="tel" />
          <div className="sm:col-span-2">
            <Field
              name="line1"
              label={f.line1}
              placeholder={f.line1Placeholder}
              autoComplete="address-line1"
            />
          </div>
          <div className="sm:col-span-2">
            <Field name="line2" label={f.line2} autoComplete="address-line2" />
          </div>
          <Field name="ward" label={f.ward} />
          <Field name="district" label={f.district} autoComplete="address-level2" />
          <Field name="province" label={f.province} autoComplete="address-level1" />
        </div>
        {canChooseDefault && !initial.makeDefault && (
          <label className="flex items-center gap-2 text-sm">
            <input type="checkbox" className="size-4" {...form.register('makeDefault')} />
            {a.makeDefault}
          </label>
        )}
        {save.isError && (
          <p role="alert" className="text-sm text-destructive">
            {a.errors[addressErrorCode(save.error)] ?? a.errors.generic}
          </p>
        )}
        <div className="flex gap-3">
          <Button type="submit" disabled={save.isPending}>
            {save.isPending ? a.saving : a.save}
          </Button>
          <Button type="button" variant="ghost" onClick={onDone} disabled={save.isPending}>
            {a.cancel}
          </Button>
        </div>
      </form>
    </FormProvider>
  );
}

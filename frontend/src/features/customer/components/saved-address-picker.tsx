'use client';

import Link from 'next/link';
import { useEffect, useMemo, useRef } from 'react';
import { useFormContext, useWatch, type UseFormReturn } from 'react-hook-form';
import { useSession } from '@/features/identity';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { Label } from '@/shared/ui/label';
import { useAddressBook } from '../hooks/use-address-book';
import { addressLine } from '../lib/address-schema';
import type { SavedAddress } from '../lib/types';

const a = t.addresses;

/** Các ô địa chỉ mà form chứa picker phải có (form checkout). */
const FIELDS = ['fullName', 'phone', 'line1', 'line2', 'ward', 'district', 'province'] as const;

/**
 * Chọn địa chỉ đã lưu ở checkout (CUS-01). Chỉ hiện khi đã đăng nhập và sổ có địa chỉ. Chọn một
 * địa chỉ thì điền các ô của form; khách vẫn sửa được, đơn chép địa chỉ lúc đặt nên không đổi sổ.
 * Mở trang lần đầu mà các ô còn trống thì điền sẵn địa chỉ mặc định.
 */
export function SavedAddressPicker() {
  const session = useSession();
  const book = useAddressBook(session.status === 'signed-in');
  const form = useFormContext();
  const values = useWatch({ control: form.control, name: [...FIELDS] }) as string[];
  const prefilled = useRef(false);

  const addresses = useMemo(() => book.data?.addresses ?? [], [book.data]);
  // Ô chọn chỉ phản ánh form: khớp hết các ô với địa chỉ nào thì là địa chỉ đó, sửa tay một ô thì
  // thành "Nhập địa chỉ khác". Không giữ state riêng nên không thể lệch với form.
  const chosen =
    addresses.find((address) => FIELDS.every((field, i) => address[field] === values[i]))?.id ?? '';

  useEffect(() => {
    if (prefilled.current || addresses.length === 0) return;
    prefilled.current = true;
    if (FIELDS.every((field) => form.getValues(field) === '')) fill(form, addresses[0]); // mặc định đứng đầu sổ
  }, [addresses, form]);

  if (addresses.length === 0) return null;
  return (
    <div className="space-y-1.5 sm:col-span-2">
      <Label htmlFor="checkout-saved-address">{a.picker}</Label>
      <select
        id="checkout-saved-address"
        className="h-10 w-full rounded-md border bg-background px-3 text-sm"
        value={chosen}
        onChange={(e) => {
          const address = addresses.find((item) => item.id === e.target.value);
          if (address) fill(form, address);
        }}
      >
        <option value="">{a.pickerOther}</option>
        {addresses.map((address) => {
          const label = `${address.fullName} – ${addressLine(address)}`;
          return (
            <option key={address.id} value={address.id}>
              {address.isDefault ? a.pickerDefault(label) : label}
            </option>
          );
        })}
      </select>
      <Link href={routes.addresses} className="text-xs text-muted-foreground underline">
        {a.manage}
      </Link>
    </div>
  );
}

function fill(form: UseFormReturn, address: SavedAddress) {
  for (const field of FIELDS) {
    form.setValue(field, address[field], { shouldDirty: true, shouldValidate: true });
  }
}

import { z } from 'zod';
import { addressFields, emptyAddress, normalizePhone } from '@/shared/lib/address-fields';
import type { AddressRequest, SavedAddress } from './types';

/** Form thêm/sửa địa chỉ: cùng ô và luật với địa chỉ ở checkout, thêm ô "đặt làm mặc định". */
export const addressFormSchema = z.object({ ...addressFields, makeDefault: z.boolean() });

export type AddressFormValues = z.input<typeof addressFormSchema>;

export const emptyAddressForm: AddressFormValues = { ...emptyAddress, makeDefault: false };

export function formValuesOf(address: SavedAddress): AddressFormValues {
  return {
    fullName: address.fullName,
    phone: address.phone,
    line1: address.line1,
    line2: address.line2,
    ward: address.ward,
    district: address.district,
    province: address.province,
    makeDefault: address.isDefault,
  };
}

/** Giá trị form (đã qua Zod: đã trim) → body gửi server. */
export function toAddressRequest(values: z.output<typeof addressFormSchema>): AddressRequest {
  return { ...values, phone: normalizePhone(values.phone) };
}

/** Body để chỉ đổi địa chỉ mặc định: gửi lại nguyên nội dung, `makeDefault: true`. */
export function makeDefaultRequest(address: SavedAddress): AddressRequest {
  return { ...formValuesOf(address), makeDefault: true };
}

/** Một dòng tóm tắt địa chỉ: các phần không trống, cách nhau bằng dấu phẩy. */
export function addressLine(address: Omit<SavedAddress, 'id' | 'isDefault'>): string {
  return [address.line1, address.line2, address.ward, address.district, address.province]
    .filter((part) => part !== '')
    .join(', ');
}

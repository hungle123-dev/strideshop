import { z } from 'zod';
import { t } from '@/shared/i18n';

/**
 * Các ô địa chỉ của mọi form (checkout, sổ địa chỉ), cùng luật với `ShippingAddress` và
 * `AddressDetails` ở backend: địa chỉ đã lưu luôn đặt đơn được. Backend vẫn kiểm lại.
 */
const MAX = 100;
const v = t.validation;
const names = t.checkout.validation.required;

const required = (name: string, max = MAX) =>
  z.string().trim().min(1, v.required(name)).max(max, v.tooLong(max));
const optional = () => z.string().trim().max(MAX, v.tooLong(MAX));

/** Như `PhoneNumber` ở backend: bỏ dấu cách . - ( ), đổi +84/84 thành 0. */
export function normalizePhone(raw: string): string {
  let digits = raw.replace(/[\s.\-()]/g, '');
  if (digits.startsWith('+84')) digits = '0' + digits.slice(3);
  else if (digits.startsWith('84') && digits.length >= 11) digits = '0' + digits.slice(2);
  return digits;
}

export const addressFields = {
  fullName: required(names.fullName),
  phone: required(names.phone, 30).refine(
    (raw) => /^0\d{9,10}$/.test(normalizePhone(raw)),
    t.checkout.validation.phone,
  ),
  line1: required(names.line1),
  line2: optional(),
  // Từ 01/07/2025 còn hai cấp: tỉnh và xã/phường (REV-07, U-11). Quận/huyện không hỏi nữa, chỉ giữ
  // giá trị của địa chỉ cũ đã lưu để gửi lại nguyên vẹn.
  ward: required(names.ward),
  district: optional(),
  province: required(names.province),
};

export const emptyAddress = {
  fullName: '',
  phone: '',
  line1: '',
  line2: '',
  ward: '',
  district: '',
  province: '',
};

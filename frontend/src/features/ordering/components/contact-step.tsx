import { SavedAddressPicker } from '@/features/customer';
import { t } from '@/shared/i18n';
import { TextField } from '@/shared/components/text-field';
import type { CheckoutValues } from '../lib/checkout-schema';

const f = t.checkout.fields;

/** Tên ô sai chính tả thì lỗi lúc biên dịch. */
function Field(
  props: { name: keyof CheckoutValues } & Omit<React.ComponentProps<typeof TextField>, 'form'>,
) {
  return <TextField form="checkout" {...props} />;
}

/**
 * Bước 1: email + địa chỉ nhập tự do (M3 plan D-11, chưa có API đơn vị hành chính). Đã đăng nhập
 * và có sổ địa chỉ thì chọn được địa chỉ đã lưu (CUS-01).
 */
export function ContactStep() {
  return (
    <div className="grid gap-4 sm:grid-cols-2">
      <div className="sm:col-span-2">
        <Field name="email" label={f.email} hint={f.emailHint} type="email" autoComplete="email" />
      </div>
      <SavedAddressPicker />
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
  );
}

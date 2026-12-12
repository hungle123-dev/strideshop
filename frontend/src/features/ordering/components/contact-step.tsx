import { t } from '@/shared/i18n';
import { TextField } from './text-field';

const f = t.checkout.fields;

/** Bước 1: email + địa chỉ nhập tự do (M3 plan D-11, chưa có API đơn vị hành chính). */
export function ContactStep() {
  return (
    <div className="grid gap-4 sm:grid-cols-2">
      <div className="sm:col-span-2">
        <TextField
          name="email"
          label={f.email}
          hint={f.emailHint}
          type="email"
          autoComplete="email"
        />
      </div>
      <TextField name="fullName" label={f.fullName} autoComplete="name" />
      <TextField name="phone" label={f.phone} type="tel" autoComplete="tel" inputMode="tel" />
      <div className="sm:col-span-2">
        <TextField
          name="line1"
          label={f.line1}
          placeholder={f.line1Placeholder}
          autoComplete="address-line1"
        />
      </div>
      <div className="sm:col-span-2">
        <TextField name="line2" label={f.line2} autoComplete="address-line2" />
      </div>
      <TextField name="ward" label={f.ward} />
      <TextField name="district" label={f.district} autoComplete="address-level2" />
      <TextField name="province" label={f.province} autoComplete="address-level1" />
    </div>
  );
}

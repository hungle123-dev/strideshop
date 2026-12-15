import type { Metadata } from 'next';
import { AddressBookManager } from '@/features/customer';
import { t } from '@/shared/i18n';

export const metadata: Metadata = { title: t.addresses.title };

/** Sổ địa chỉ (CUS-01): dữ liệu tải ở client, `AccountGate` của layout đã bắt đăng nhập. */
export default function AddressesPage() {
  return (
    <>
      <h1 className="mb-6 font-heading text-3xl font-bold uppercase">{t.addresses.title}</h1>
      <AddressBookManager />
    </>
  );
}

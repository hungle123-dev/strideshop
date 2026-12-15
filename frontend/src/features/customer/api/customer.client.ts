import { apiData } from '@/shared/lib/api-client';
import type { AddressBook, AddressRequest } from '../lib/types';

/**
 * Sổ địa chỉ của tài khoản đang đăng nhập (CUS-01, docs/06 §4.4). Mọi thao tác trả cả sổ, địa chỉ
 * mặc định đứng đầu, nên không cần tải lại sau khi sửa.
 */
export const customerApi = {
  addressBook: () => apiData<AddressBook>('/me/addresses', { cache: 'no-store' }),
  addAddress: (body: AddressRequest) =>
    apiData<AddressBook>('/me/addresses', {
      method: 'POST',
      cache: 'no-store',
      body: JSON.stringify(body),
    }),
  editAddress: (id: string, body: AddressRequest) =>
    apiData<AddressBook>(`/me/addresses/${encodeURIComponent(id)}`, {
      method: 'PUT',
      cache: 'no-store',
      body: JSON.stringify(body),
    }),
  removeAddress: (id: string) =>
    apiData<AddressBook>(`/me/addresses/${encodeURIComponent(id)}`, {
      method: 'DELETE',
      cache: 'no-store',
    }),
};

export const customerKeys = {
  addressBook: ['customer', 'addresses'] as const,
};

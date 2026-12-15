'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ApiError } from '@/shared/lib/api-client';
import { customerApi, customerKeys } from '../api/customer.client';
import type { AddressBook, AddressRequest } from '../lib/types';

/** Sổ địa chỉ; `enabled = false` khi chưa đăng nhập (checkout của khách vãng lai). */
export function useAddressBook(enabled = true) {
  return useQuery({
    queryKey: customerKeys.addressBook,
    queryFn: customerApi.addressBook,
    enabled,
    retry: false,
  });
}

/**
 * Thêm (không có `id`) hoặc sửa một địa chỉ. Server trả cả sổ: đặt thẳng vào cache. 404 nghĩa là
 * địa chỉ vừa bị xóa ở tab khác: tải lại sổ để trang đúng với server.
 */
export function useSaveAddress() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, body }: { id?: string; body: AddressRequest }) =>
      id ? customerApi.editAddress(id, body) : customerApi.addAddress(body),
    onSuccess: (book: AddressBook) => queryClient.setQueryData(customerKeys.addressBook, book),
    onError: (error) => reloadIfStale(error, queryClient),
  });
}

export function useRemoveAddress() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => customerApi.removeAddress(id),
    onSuccess: (book: AddressBook) => queryClient.setQueryData(customerKeys.addressBook, book),
    onError: (error) => reloadIfStale(error, queryClient),
  });
}

function reloadIfStale(error: unknown, queryClient: ReturnType<typeof useQueryClient>) {
  if (error instanceof ApiError && (error.status === 404 || error.status === 409)) {
    void queryClient.invalidateQueries({ queryKey: customerKeys.addressBook });
  }
}

export function addressErrorCode(error: unknown): string {
  return error instanceof ApiError && error.code ? error.code : 'generic';
}

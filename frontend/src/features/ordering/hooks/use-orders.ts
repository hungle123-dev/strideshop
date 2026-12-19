'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ApiError } from '@/shared/lib/api-client';
import { orderingApi, orderingKeys } from '../api/ordering.client';
import type { OrderDetail } from '../lib/types';

/**
 * Đơn của tài khoản đang đăng nhập (WEB-13). Đơn đổi trạng thái ở nơi khác (vừa đặt, webhook, nhân
 * viên) nên mở trang là tải lại, không dùng bản nhớ 30 giây mặc định.
 */
const ALWAYS_FRESH = { staleTime: 0, retry: false };

export function useOrders(page: number) {
  return useQuery({
    ...ALWAYS_FRESH,
    queryKey: orderingKeys.accountOrders(page),
    queryFn: () => orderingApi.accountOrders(page),
  });
}

export function useAccountOrder(orderNumber: string) {
  return useQuery({
    ...ALWAYS_FRESH,
    queryKey: orderingKeys.accountOrder(orderNumber),
    queryFn: () => orderingApi.accountOrder(orderNumber),
  });
}

/**
 * Hủy đơn (WEB-14). Xong thì đặt luôn đơn mới vào cache, khỏi tải lại. 409 nghĩa là đơn đã đổi ở
 * nơi khác (nhân viên vừa xử lý, tab khác vừa hủy): tải lại đơn để trang nói đúng tình trạng mới.
 * Danh sách đơn tải lại trong cả hai trường hợp, vì trạng thái trong đó đã cũ.
 */
export function useCancelOrder(orderNumber: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => orderingApi.cancelOrder(orderNumber),
    onSuccess: (order: OrderDetail) => {
      queryClient.setQueryData(orderingKeys.accountOrder(orderNumber), order);
    },
    onError: (error) => {
      if (error instanceof ApiError && error.status === 409) {
        void queryClient.invalidateQueries({ queryKey: orderingKeys.accountOrder(orderNumber) });
      }
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: orderingKeys.allAccountOrders }),
  });
}

/** Tra cứu đơn (ORD-13): một lần bấm là một lần hỏi, không cache, không tự thử lại. */
export function useOrderLookup() {
  return useMutation({
    mutationFn: ({ orderNumber, email }: { orderNumber: string; email: string }) =>
      orderingApi.lookUpOrder(orderNumber, email),
  });
}

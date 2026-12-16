'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { orderingApi, orderingKeys } from '../api/ordering.client';
import type { TransitionRequest } from '../lib/types';

/** Đơn của mọi khách (WEB-16). Nhiều người cùng xử lý nên mở trang là tải lại. */
const ALWAYS_FRESH = { staleTime: 0, retry: false };

export function useStaffOrders(query: string) {
  return useQuery({
    ...ALWAYS_FRESH,
    queryKey: orderingKeys.staffOrders(query),
    queryFn: () => orderingApi.staffOrders(query),
  });
}

export function useStaffOrder(orderNumber: string) {
  return useQuery({
    ...ALWAYS_FRESH,
    queryKey: orderingKeys.staffOrder(orderNumber),
    queryFn: () => orderingApi.staffOrder(orderNumber),
  });
}

/**
 * Chuyển trạng thái. Thành công hay lỗi đều tải lại đơn, và chờ tải xong mới hết `isPending`: nút bị
 * khóa tới khi màn hình biết đơn đang ở đâu thật, kể cả khi request đã chạy mà mất câu trả lời.
 */
export function useTransitionOrder(orderNumber: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (request: TransitionRequest) => orderingApi.transitionOrder(orderNumber, request),
    onSettled: () => {
      void queryClient.invalidateQueries({ queryKey: orderingKeys.allStaffOrders });
      return queryClient.invalidateQueries({ queryKey: orderingKeys.staffOrder(orderNumber) });
    },
  });
}

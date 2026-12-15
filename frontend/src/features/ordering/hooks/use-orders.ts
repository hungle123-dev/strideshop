'use client';

import { useQuery } from '@tanstack/react-query';
import { orderingApi, orderingKeys } from '../api/ordering.client';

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

'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { toast } from 'sonner';
import { cartKeys, rememberShortLines } from '@/features/cart';
import { routes } from '@/shared/lib/routes';
import { orderingApi, orderingKeys } from '../api/ordering.client';
import { attemptKey, forgetAttempt } from '../lib/idempotency-key';
import {
  isCartProblem,
  isFinalFailure,
  orderingErrorMessage,
  shortagesOf,
} from '../lib/ordering-errors';
import type { PlaceOrderRequest, ShippingMethod } from '../lib/types';

/** Tổng tiền tính ở server cho giỏ hiện tại (FR-CHK-09); client không tự cộng giá. */
export function useCheckoutQuote(shippingMethod: ShippingMethod) {
  return useQuery({
    queryKey: orderingKeys.quote(shippingMethod),
    queryFn: () => orderingApi.quote(shippingMethod),
    retry: false,
  });
}

export function useOrderDetail(orderNumber: string) {
  return useQuery({
    queryKey: orderingKeys.order(orderNumber),
    queryFn: () => orderingApi.order(orderNumber),
    retry: false,
  });
}

/**
 * Gửi đơn (WEB-10). Bấm "Đặt hàng" nhiều lần hay mạng chập chờn vẫn chỉ một đơn:
 *
 * 1. Dựng body JSON một lần; {@link attemptKey} trả cùng key cho cùng body (xem idempotency-key).
 * 2. Thành công → bỏ lượt đã xong, giỏ trên server đã đổi (COD xóa giỏ) nên tải lại cache giỏ,
 *    sang trang xác nhận.
 * 3. Lỗi:
 *    - 4xx mà server đã lưu → bỏ lượt, lần sau là lượt mới;
 *    - lỗi mạng, 5xx, `REQUEST_IN_PROGRESS` → giữ key, bấm lại an toàn;
 *    - lỗi về giỏ (thiếu hàng, giỏ trống, hàng ngừng bán) → về `/cart`, đánh dấu dòng thiếu.
 */
export function usePlaceOrder() {
  const queryClient = useQueryClient();
  const router = useRouter();

  return useMutation({
    // Mặc định TanStack *tạm dừng* mutation khi trình duyệt báo offline: nút treo ở "Đang đặt
    // hàng…" không lời giải thích. 'always' cho gửi luôn: mất mạng thì báo lỗi ngay, key được giữ
    // nên bấm lại vẫn là cùng một lượt.
    networkMode: 'always',
    mutationFn: async (request: PlaceOrderRequest) => {
      const body = JSON.stringify(request);
      try {
        const placed = await orderingApi.placeOrder(body, attemptKey(body));
        forgetAttempt();
        return placed;
      } catch (error) {
        if (isFinalFailure(error)) forgetAttempt();
        throw error;
      }
    },
    onSuccess: (placed) => {
      void queryClient.invalidateQueries({ queryKey: cartKeys.cart });
      router.push(routes.orderConfirmation(placed.orderNumber));
    },
    onError: (error) => {
      toast.error(orderingErrorMessage(error));
      if (isCartProblem(error)) {
        rememberShortLines(
          shortagesOf(error).map(({ skuId, available }) => ({ skuId, available })),
        );
        void queryClient.invalidateQueries({ queryKey: cartKeys.cart });
        router.push(routes.cart);
      }
    },
  });
}

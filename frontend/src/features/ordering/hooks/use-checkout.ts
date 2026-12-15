'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { useState } from 'react';
import { toast } from 'sonner';
import { cartKeys, cartRevision, rememberShortLines } from '@/features/cart';
import { routes } from '@/shared/lib/routes';
import { orderingApi, orderingKeys } from '../api/ordering.client';
import { attemptKey, forgetAttempt } from '../lib/idempotency-key';
import {
  isCartProblem,
  isFinalFailure,
  orderingErrorMessage,
  priceChangeOf,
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

/** Đơn thẻ vừa trả xong: webhook thường tới trong vài giây, nên hỏi lại mỗi 2 giây trong 30 giây. */
export const PAYMENT_POLL_INTERVAL_MS = 2000;
export const PAYMENT_POLL_WINDOW_MS = 30_000;

/**
 * Đơn vừa đặt. `pollWhilePending`: đơn còn `PENDING_PAYMENT` thì hỏi lại
 * tới khi webhook đổi trạng thái hoặc hết thời gian chờ (tính từ lúc mở trang); `pollingStopped`
 * cho trang biết đã thôi chờ để mời khách tải lại hoặc quay lại nhập thẻ.
 */
export function useOrderDetail(orderNumber: string, { pollWhilePending = false } = {}) {
  const [openedAt] = useState(() => Date.now());
  const query = useQuery({
    queryKey: orderingKeys.order(orderNumber),
    queryFn: () => orderingApi.order(orderNumber),
    retry: false,
    refetchInterval: (q) =>
      pollWhilePending &&
      q.state.data?.status === 'PENDING_PAYMENT' &&
      q.state.dataUpdatedAt - openedAt < PAYMENT_POLL_WINDOW_MS
        ? PAYMENT_POLL_INTERVAL_MS
        : false,
  });
  const pollingStopped =
    query.data?.status === 'PENDING_PAYMENT' &&
    (!pollWhilePending || query.dataUpdatedAt - openedAt >= PAYMENT_POLL_WINDOW_MS);
  return { ...query, pollingStopped };
}

/**
 * PaymentIntent cho bước nhập thẻ (WEB-11). Là POST nhưng gọi lại an toàn (REV-01), nên dùng
 * query: mở lại trang thì hỏi lại, server trả đúng lần thử đang mở hoặc tạo lần mới nếu lần cũ đã
 * bị hủy. Không tự hỏi lại khi đổi tab: `clientSecret` đang dùng trong Payment Element không
 * được đổi giữa chừng.
 */
export function useCardPayment(orderNumber: string, enabled: boolean) {
  return useQuery({
    queryKey: orderingKeys.payment(orderNumber),
    queryFn: () => orderingApi.startPayment(orderNumber),
    enabled,
    retry: false,
    staleTime: Infinity,
    gcTime: 0,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  });
}

/**
 * Gửi đơn (WEB-10). Bấm "Đặt hàng" nhiều lần hay mạng chập chờn vẫn chỉ một đơn:
 *
 * 1. Dựng body JSON một lần; {@link attemptKey} trả cùng key cho cùng body và cùng giỏ (xem
 *    idempotency-key).
 * 2. Thành công → bỏ lượt đã xong, giỏ trên server đã đổi (COD xóa giỏ) nên tải lại cache giỏ;
 *    COD sang trang xác nhận, thẻ sang trang nhập thẻ (WEB-11).
 * 3. Lỗi:
 *    - 4xx mà server đã lưu → bỏ lượt, lần sau là lượt mới;
 *    - lỗi mạng, 5xx, `REQUEST_IN_PROGRESS` → giữ key, bấm lại an toàn;
 *    - lỗi về giỏ (thiếu hàng, giỏ trống, hàng ngừng bán, tab khác vừa đặt giỏ này) → về `/cart`,
 *      đánh dấu dòng thiếu;
 *    - `PRICE_CHANGED` (BD-12) → ở lại, tải lại tóm tắt; khách đặt lại với tổng mới.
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
        const placed = await orderingApi.placeOrder(body, attemptKey(body, cartRevision()));
        forgetAttempt();
        return placed;
      } catch (error) {
        if (isFinalFailure(error)) forgetAttempt();
        throw error;
      }
    },
    onSuccess: (placed) => {
      void queryClient.invalidateQueries({ queryKey: cartKeys.cart });
      // Thẻ: đơn đã giữ hàng, chờ nhập thẻ (bước 4). COD: đã xác nhận.
      router.push(
        placed.status === 'PENDING_PAYMENT'
          ? routes.orderPayment(placed.orderNumber)
          : routes.orderConfirmation(placed.orderNumber),
      );
    },
    onError: (error) => {
      if (priceChangeOf(error)) {
        // BD-12: chưa đặt gì. Ở lại bước 3, tải lại tóm tắt để khách thấy tổng mới; lời báo nằm
        // ngay cạnh nút (CheckoutFlow), lần bấm sau gửi tổng mới nên tự có key mới.
        void queryClient.invalidateQueries({ queryKey: orderingKeys.allQuotes });
        return;
      }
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

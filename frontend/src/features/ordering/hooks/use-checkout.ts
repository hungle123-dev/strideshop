'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { useState } from 'react';
import { toast } from 'sonner';
import { announceCartChanged, cartApi, cartKeys } from '@/features/cart';
import { routes } from '@/shared/lib/routes';
import { orderingApi, orderingKeys } from '../api/ordering.client';
import { forgetDraft, rememberPlacedOrder } from '../lib/checkout-draft';
import { attemptKey, forgetAttempt } from '../lib/idempotency-key';
import {
  isCartProblem,
  isFinalFailure,
  isSummaryOutdated,
  orderingErrorMessage,
} from '../lib/ordering-errors';
import type { PlaceOrderRequest, ShippingMethod } from '../lib/types';

/**
 * Tổng tiền tính ở server cho giỏ hiện tại (FR-CHK-09); client không tự cộng giá. Kèm phiên bản giỏ
 * để đặt đơn gửi lại (REV-07, U-1). Không bao giờ coi là còn mới (T-8): mở lại trang, bấm Back, quay
 * lại tab là hỏi lại server, nên tóm tắt đang hiện luôn là giỏ thật (U-2).
 */
export function useCheckoutQuote(shippingMethod: ShippingMethod) {
  return useQuery({
    queryKey: orderingKeys.quote(shippingMethod),
    queryFn: () => orderingApi.quote(shippingMethod),
    retry: false,
    staleTime: 0,
    refetchOnMount: 'always',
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
 * 2. Thành công → bỏ lượt đã xong và bản nháp form. Hàng đã rời giỏ trong cùng transaction với đơn
 *    (REV-07 Q-2), nên đọc lại giỏ là thấy ngay, và báo tab khác. COD sang trang xác nhận, thẻ sang
 *    trang nhập thẻ (WEB-11).
 * 3. Lỗi:
 *    - 4xx mà server đã lưu → bỏ lượt, lần sau là lượt mới;
 *    - lỗi mạng, 5xx, `REQUEST_IN_PROGRESS` → giữ key, bấm lại an toàn;
 *    - lỗi về giỏ (thiếu hàng, giỏ trống, hàng ngừng bán) → về `/cart`, đánh dấu dòng thiếu;
 *    - `PRICE_CHANGED` (BD-12) hoặc `CART_CHANGED` (U-1): tóm tắt đang hiện đã cũ → ở lại, tải lại
 *      tóm tắt; khách xem rồi bấm lại. Lần bấm sau có body mới nên tự có key mới.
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
      // Đơn thẻ chưa trả là việc mua dở: giữ bản nháp để "Đổi cách thanh toán" không bắt gõ lại
      // địa chỉ. Trả xong thì trang xác nhận xóa.
      if (placed.status !== 'PENDING_PAYMENT') forgetDraft();
      rememberPlacedOrder(placed.orderNumber, placed.reservationExpiresAt);
      void queryClient.invalidateQueries({ queryKey: cartKeys.cart });
      announceCartChanged();
      // Thẻ: đơn đã giữ hàng, chờ nhập thẻ (bước 4). COD: đã xác nhận.
      router.push(
        placed.status === 'PENDING_PAYMENT'
          ? routes.orderPayment(placed.orderNumber)
          : routes.orderConfirmation(placed.orderNumber),
      );
    },
    onError: (error) => {
      if (isSummaryOutdated(error)) {
        // Chưa đặt gì. Ở lại, tải lại tóm tắt để khách thấy giỏ và tổng mới; lời báo nằm ngay cạnh
        // nút (CheckoutFlow).
        void queryClient.invalidateQueries({ queryKey: orderingKeys.allQuotes });
        return;
      }
      toast.error(orderingErrorMessage(error));
      if (isCartProblem(error)) {
        // Giỏ tải lại tự đánh dấu dòng thiếu theo tồn kho hiện tại (CART-03).
        void queryClient.invalidateQueries({ queryKey: cartKeys.cart });
        router.push(routes.cart);
      }
    },
  });
}

/**
 * Bỏ một đơn chưa trả tiền (REV-07, U-7): "Đổi cách thanh toán" và "Hủy" ở trang nhập thẻ, trang
 * đơn. Server đưa hàng về giỏ trong cùng transaction, nên checkout mở ngay sau đó đã có hàng. Khách
 * vãng lai dùng được nhờ cookie `order_access`.
 *
 * @param then `checkout`: mở lại checkout để chọn cách trả khác; `order`: ở lại xem đơn đã hủy
 */
export function useCancelUnpaidOrder(orderNumber: string, then: 'checkout' | 'order') {
  const queryClient = useQueryClient();
  const router = useRouter();
  return useMutation({
    mutationFn: () => orderingApi.cancelUnpaid(orderNumber),
    onSuccess: async (order) => {
      // Ở lại xem đơn thì cập nhật đơn ngay. Đổi cách thanh toán thì không: trang nhập thẻ thấy đơn
      // đã hủy sẽ tự chuyển sang trang xác nhận, đè lên lệnh mở checkout.
      if (then === 'order') queryClient.setQueryData(orderingKeys.order(orderNumber), order);
      void queryClient.invalidateQueries({ queryKey: orderingKeys.allAccountOrders });
      announceCartChanged();
      // theo tiền tố: cả mini-cart (`cartKeys.count`) lẫn giỏ đầy đủ; fetchQuery bên dưới chỉ đọc giỏ
      void queryClient.invalidateQueries({ queryKey: cartKeys.cart });
      if (then === 'order') {
        router.push(routes.orderConfirmation(orderNumber));
        return;
      }
      // REV-08: giỏ có thêm hàng ngoài đơn vừa bỏ thì mở checkout là tính tiền cả những món đó.
      // Về giỏ để khách xem trước (trang giỏ báo hàng của đơn đã về); chỉ hàng của đơn thì đi tiếp.
      const cart = await queryClient
        .fetchQuery({ queryKey: cartKeys.cart, queryFn: cartApi.get, staleTime: 0 })
        .catch(() => null);
      router.push(cart && hasMoreThan(cart.lines, order.lines) ? routes.cart : routes.checkout);
    },
    onError: (error) => {
      toast.error(orderingErrorMessage(error));
      // vừa trả xong, hoặc đã hết hạn: trang tự đọc lại và nói đúng trạng thái
      void queryClient.invalidateQueries({ queryKey: orderingKeys.order(orderNumber) });
    },
  });
}

/** Giỏ có món, hay số lượng, mà đơn không có. */
function hasMoreThan(
  cart: readonly { skuId: string; quantity: number }[],
  order: readonly { skuId: string; quantity: number }[],
): boolean {
  const ordered = new Map<string, number>();
  for (const line of order) ordered.set(line.skuId, (ordered.get(line.skuId) ?? 0) + line.quantity);
  return cart.some((line) => line.quantity > (ordered.get(line.skuId) ?? 0));
}

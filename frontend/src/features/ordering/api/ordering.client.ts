import { apiData, apiFetch, type PageResponse } from '@/shared/lib/api-client';
import { withQuery } from '@/shared/lib/routes';
import type {
  CardPayment,
  CheckoutQuote,
  OrderDetail,
  OrderSummary,
  PlacedOrder,
  ShippingMethod,
  ShippingPolicy,
  StaffOrderDetail,
  StaffOrderSummary,
  TransitionRequest,
} from '../lib/types';

/**
 * Gọi Checkout API (docs/06 §4.3) từ trình duyệt: giỏ (`cart_id`) và quyền xem đơn
 * (`order_access`) là cookie HttpOnly nên phải đi qua `/api/v1` cùng domain, không cache.
 */
export const orderingApi = {
  quote: (shippingMethod: ShippingMethod) =>
    apiData<CheckoutQuote>('/checkout/quote', {
      method: 'POST',
      cache: 'no-store',
      body: JSON.stringify({ shippingMethod }),
    }),
  /** `body` là JSON đã dựng sẵn: chính chuỗi này quyết định có dùng lại `idempotencyKey`. */
  placeOrder: (body: string, idempotencyKey: string) =>
    apiData<PlacedOrder>('/checkout/orders', {
      method: 'POST',
      cache: 'no-store',
      headers: { 'Idempotency-Key': idempotencyKey },
      body,
    }),
  order: (orderNumber: string) =>
    apiData<OrderDetail>(`/checkout/orders/${encodeURIComponent(orderNumber)}`, {
      cache: 'no-store',
    }),
  /**
   * PaymentIntent để nhập thẻ (REV-01). Gọi lại an toàn: server trả lại lần thử đang mở, hoặc tạo
   * lần thử mới khi lần trước đã bị hủy (ARCH-01). Cổng lỗi → 503, gọi lại sau.
   */
  startPayment: (orderNumber: string) =>
    apiData<CardPayment>(`/checkout/orders/${encodeURIComponent(orderNumber)}/payment`, {
      method: 'POST',
      cache: 'no-store',
    }),
  /**
   * Bỏ đơn chưa trả (REV-07): hàng về giỏ. Quyền như khi xem đơn (tài khoản hoặc cookie
   * `order_access`). 409: đơn vừa được trả hoặc đã kết thúc; 503: tiền chưa rõ, thử lại.
   */
  cancelUnpaid: (orderNumber: string) =>
    apiData<OrderDetail>(`/checkout/orders/${encodeURIComponent(orderNumber)}/cancel`, {
      method: 'POST',
      cache: 'no-store',
    }),
  /** Điều kiện giao hàng tiêu chuẩn (REV-07, U-12): đúng con số server tính. */
  shippingPolicy: () => apiData<ShippingPolicy>('/checkout/shipping-policy'),
  /** Đơn của tài khoản (ORD-08): cần đăng nhập, đơn của người khác là 404. */
  accountOrders: (page: number) =>
    apiFetch<PageResponse<OrderSummary>>(`/orders?page=${page}`, { cache: 'no-store' }),
  accountOrder: (orderNumber: string) =>
    apiData<OrderDetail>(`/orders/${encodeURIComponent(orderNumber)}`, { cache: 'no-store' }),
  /**
   * Hủy đơn của mình (ORD-09). Trả đơn sau khi hủy, kèm `refundStatus`. 409: đơn đã đổi trạng thái
   * (đang xử lý, đã hủy) hoặc vừa bị đổi cùng lúc; 503 `PAYMENT_NOT_SETTLED`: tiền chưa rõ, thử lại.
   */
  cancelOrder: (orderNumber: string) =>
    apiData<OrderDetail>(`/orders/${encodeURIComponent(orderNumber)}/cancel`, {
      method: 'POST',
      cache: 'no-store',
    }),
  /**
   * Tra cứu đơn bằng mã và email lúc đặt (ORD-13), không cần đăng nhập. Số điện thoại, địa chỉ, email
   * trả về đã che. Sai bất kỳ gì cũng là 404 `ORDER_NOT_FOUND`; thử quá nhiều lần thì 429.
   */
  lookUpOrder: (orderNumber: string, email: string) =>
    apiData<OrderDetail>('/orders/lookup', {
      method: 'POST',
      cache: 'no-store',
      body: JSON.stringify({ orderNumber, email }),
    }),
  /** Đơn của mọi khách (WEB-16): chỉ STAFF, ADMIN. `query` do `staffFilterQuery` dựng. */
  staffOrders: (query: string) =>
    apiFetch<PageResponse<StaffOrderSummary>>(withQuery('/admin/orders', query), {
      cache: 'no-store',
    }),
  staffOrder: (orderNumber: string) =>
    apiData<StaffOrderDetail>(`/admin/orders/${encodeURIComponent(orderNumber)}`, {
      cache: 'no-store',
    }),
  /** 409: đơn không còn ở trạng thái đang nhìn thấy, hoặc người khác đổi cùng lúc. */
  transitionOrder: (orderNumber: string, request: TransitionRequest) =>
    apiData<OrderDetail>(`/admin/orders/${encodeURIComponent(orderNumber)}/transitions`, {
      method: 'POST',
      cache: 'no-store',
      body: JSON.stringify(request),
    }),
};

export const orderingKeys = {
  quote: (shippingMethod: ShippingMethod) => ['checkout', 'quote', shippingMethod] as const,
  /** Mọi báo giá, mọi cách giao hàng. */
  allQuotes: ['checkout', 'quote'] as const,
  order: (orderNumber: string) => ['checkout', 'order', orderNumber] as const,
  payment: (orderNumber: string) => ['checkout', 'payment', orderNumber] as const,
  shippingPolicy: ['checkout', 'shipping-policy'] as const,
  accountOrders: (page: number) => ['orders', 'list', page] as const,
  /** Mọi trang của danh sách đơn. */
  allAccountOrders: ['orders', 'list'] as const,
  accountOrder: (orderNumber: string) => ['orders', 'detail', orderNumber] as const,
  staffOrders: (query: string) => ['staff-orders', 'list', query] as const,
  /** Mọi bộ lọc, mọi trang. */
  allStaffOrders: ['staff-orders', 'list'] as const,
  staffOrder: (orderNumber: string) => ['staff-orders', 'detail', orderNumber] as const,
};

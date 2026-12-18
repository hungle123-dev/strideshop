import type { Schemas } from '@/shared/lib/api-types';

export type CheckoutQuote = Schemas['CheckoutQuoteResponse'];
export type PlaceOrderRequest = Schemas['PlaceOrderRequest'];
export type PlacedOrder = Schemas['PlacedOrderResponse'];
export type OrderDetail = Schemas['OrderDetailResponse'];
export type OrderSummary = Schemas['OrderSummaryResponse'];
export type OrderStatus = OrderDetail['status'];
export type StaffOrderSummary = Schemas['StaffOrderSummaryResponse'];
export type StaffOrderDetail = Schemas['StaffOrderDetailResponse'];
export type TransitionRequest = Schemas['TransitionOrderRequest'];
export type StaffStep = TransitionRequest['to'];
export type CardPayment = Schemas['PaymentIntentResponse'];
export type ShippingMethod = PlaceOrderRequest['shippingMethod'];
export type ShippingPolicy = Schemas['ShippingPolicyResponse'];

/** Phần chung của quote và đơn đã đặt mà tóm tắt đơn cần. */
export type OrderTotals = Pick<
  CheckoutQuote,
  'lines' | 'subtotal' | 'discount' | 'shippingFee' | 'total'
>;

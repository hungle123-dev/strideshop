import type { Schemas } from '@/shared/lib/api-types';

export type CheckoutQuote = Schemas['CheckoutQuoteResponse'];
export type PlaceOrderRequest = Schemas['PlaceOrderRequest'];
export type PlacedOrder = Schemas['PlacedOrderResponse'];
export type OrderDetail = Schemas['OrderDetailResponse'];
export type ShippingMethod = PlaceOrderRequest['shippingMethod'];
export type PaymentMethod = PlaceOrderRequest['paymentMethod'];

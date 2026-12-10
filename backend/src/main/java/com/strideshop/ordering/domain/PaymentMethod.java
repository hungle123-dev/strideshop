package com.strideshop.ordering.domain;

/** How the customer pays (FR-CHK-06). */
public enum PaymentMethod {
  /** Card via Stripe; the order waits for the payment webhook. */
  CARD,
  /** Cash on delivery; the order is confirmed right away. */
  COD
}

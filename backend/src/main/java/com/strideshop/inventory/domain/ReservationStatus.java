package com.strideshop.inventory.domain;

public enum ReservationStatus {
  /** Stock is held, waiting for payment. */
  ACTIVE,
  /** Payment succeeded; the stock left the warehouse count. */
  COMMITTED,
  /** Expired or cancelled; the stock is available again. */
  RELEASED
}

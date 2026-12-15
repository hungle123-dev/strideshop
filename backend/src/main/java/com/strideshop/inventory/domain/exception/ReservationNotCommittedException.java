package com.strideshop.inventory.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceConflictException;
import com.strideshop.inventory.domain.model.ReservationStatus;

/** Chỉ hàng đã bán ({@code COMMITTED}) mới nhập lại kho được, và chỉ một lần (ORD-09). */
public class ReservationNotCommittedException extends ResourceConflictException {

    public ReservationNotCommittedException(UUID reservationId, ReservationStatus status) {
        super(
                "RESERVATION_NOT_COMMITTED",
                "Reservation " + reservationId + " is " + status + ", not sold");
    }
}

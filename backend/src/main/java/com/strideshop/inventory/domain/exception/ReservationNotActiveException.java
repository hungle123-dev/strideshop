package com.strideshop.inventory.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceConflictException;
import com.strideshop.inventory.domain.model.ReservationStatus;

public class ReservationNotActiveException extends ResourceConflictException {

    public ReservationNotActiveException(UUID reservationId, ReservationStatus status) {
        super("RESERVATION_NOT_ACTIVE", "Reservation " + reservationId + " is already " + status);
    }
}

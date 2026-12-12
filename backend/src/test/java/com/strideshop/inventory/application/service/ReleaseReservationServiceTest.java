package com.strideshop.inventory.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import com.strideshop.inventory.application.port.driven.ReservationRepositoryPort;
import com.strideshop.inventory.application.port.driven.StockReservationPort;
import com.strideshop.inventory.domain.exception.ReservationNotActiveException;
import com.strideshop.inventory.domain.model.Reservation;
import com.strideshop.inventory.domain.model.ReservationLine;
import com.strideshop.inventory.domain.model.ReservationStatus;

class ReleaseReservationServiceTest {

    private static final UUID LOW = UUID.fromString("10000000-0000-0000-0000-000000000000");
    private static final UUID HIGH = UUID.fromString("f0000000-0000-0000-0000-000000000000");

    private final UUID orderId = UUID.randomUUID();
    private ReservationRepositoryPort reservationRepository;
    private StockReservationPort stock;
    private ReleaseReservationService service;

    @BeforeEach
    void setUp() {
        reservationRepository = mock(ReservationRepositoryPort.class);
        stock = mock(StockReservationPort.class);
        service = new ReleaseReservationService(reservationRepository, stock);
        when(stock.release(any(), anyInt(), any())).thenReturn(true);
    }

    @Test
    void release_givesEveryLineBack_inSkuOrder_andMarksHoldReleased() {
        when(reservationRepository.findByOrderId(orderId)).thenReturn(Optional.of(hold()));

        service.release(orderId);

        InOrder order = inOrder(stock);
        order.verify(stock).release(LOW, 2, orderId);
        order.verify(stock).release(HIGH, 1, orderId);
        ArgumentCaptor<Reservation> saved = ArgumentCaptor.forClass(Reservation.class);
        verify(reservationRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(ReservationStatus.RELEASED);
    }

    @Test
    void release_twice_isRefused_beforeTouchingStock() {
        // ORD-07: two expiry runs on the same hold must not give the units back twice
        Reservation released = hold();
        released.release();
        when(reservationRepository.findByOrderId(orderId)).thenReturn(Optional.of(released));

        assertThatThrownBy(() -> service.release(orderId))
                .isInstanceOf(ReservationNotActiveException.class)
                .hasFieldOrPropertyWithValue("code", "RESERVATION_NOT_ACTIVE");
        verifyNoInteractions(stock);
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void release_withoutHold_isAProgrammingError() {
        when(reservationRepository.findByOrderId(orderId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.release(orderId))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(stock);
    }

    @Test
    void release_whenStockNoLongerHoldsTheLine_failsSoTheTransactionRollsBack() {
        when(reservationRepository.findByOrderId(orderId)).thenReturn(Optional.of(hold()));
        when(stock.release(HIGH, 1, orderId)).thenReturn(false);

        assertThatThrownBy(() -> service.release(orderId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(HIGH.toString());
        verify(reservationRepository, never()).save(any());
    }

    private Reservation hold() {
        return Reservation.create(
                orderId,
                List.of(new ReservationLine(HIGH, 1), new ReservationLine(LOW, 2)),
                Instant.parse("2026-12-11T10:00:00Z"),
                Duration.ofMinutes(15));
    }
}

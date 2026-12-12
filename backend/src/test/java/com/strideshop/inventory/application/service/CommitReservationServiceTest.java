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

class CommitReservationServiceTest {

    private static final UUID LOW = UUID.fromString("10000000-0000-0000-0000-000000000000");
    private static final UUID HIGH = UUID.fromString("f0000000-0000-0000-0000-000000000000");

    private final UUID orderId = UUID.randomUUID();
    private ReservationRepositoryPort reservationRepository;
    private StockReservationPort stock;
    private CommitReservationService service;

    @BeforeEach
    void setUp() {
        reservationRepository = mock(ReservationRepositoryPort.class);
        stock = mock(StockReservationPort.class);
        service = new CommitReservationService(reservationRepository, stock);
        when(stock.commit(any(), anyInt(), any())).thenReturn(true);
    }

    @Test
    void commit_takesEveryLineOutOfStock_inSkuOrder_andMarksHoldCommitted() {
        when(reservationRepository.findByOrderId(orderId)).thenReturn(Optional.of(hold()));

        service.commit(orderId);

        InOrder order = inOrder(stock);
        order.verify(stock).commit(LOW, 2, orderId);
        order.verify(stock).commit(HIGH, 1, orderId);
        ArgumentCaptor<Reservation> saved = ArgumentCaptor.forClass(Reservation.class);
        verify(reservationRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(ReservationStatus.COMMITTED);
    }

    @Test
    void commit_twice_isRefused_beforeTouchingStock() {
        Reservation committed = hold();
        committed.commit();
        when(reservationRepository.findByOrderId(orderId)).thenReturn(Optional.of(committed));

        assertThatThrownBy(() -> service.commit(orderId))
                .isInstanceOf(ReservationNotActiveException.class)
                .hasFieldOrPropertyWithValue("code", "RESERVATION_NOT_ACTIVE");
        verifyNoInteractions(stock);
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void commit_withoutHold_isAProgrammingError() {
        when(reservationRepository.findByOrderId(orderId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.commit(orderId)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(stock);
    }

    @Test
    void commit_whenStockNoLongerHoldsTheLine_failsSoTheTransactionRollsBack() {
        when(reservationRepository.findByOrderId(orderId)).thenReturn(Optional.of(hold()));
        when(stock.commit(HIGH, 1, orderId)).thenReturn(false);

        assertThatThrownBy(() -> service.commit(orderId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(HIGH.toString());
        verify(reservationRepository, never()).save(any());
    }

    /** Dòng không theo thứ tự SKU, như khi đọc từ DB: commit phải tự sắp. */
    private Reservation hold() {
        return Reservation.create(
                orderId,
                List.of(new ReservationLine(HIGH, 1), new ReservationLine(LOW, 2)),
                Instant.parse("2026-12-11T10:00:00Z"),
                Duration.ofMinutes(15));
    }
}

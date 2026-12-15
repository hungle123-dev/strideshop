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
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.port.driven.ReservationRepositoryPort;
import com.strideshop.inventory.application.port.driven.StockReservationPort;
import com.strideshop.inventory.domain.exception.ReservationNotCommittedException;
import com.strideshop.inventory.domain.model.Reservation;
import com.strideshop.inventory.domain.model.ReservationLine;
import com.strideshop.inventory.domain.model.ReservationStatus;

/** ORD-09, M4 plan D-9: a cancelled sale puts the units back once, in the usual lock order. */
class RestockReservationServiceTest {

    private static final UUID LOW = UUID.fromString("10000000-0000-0000-0000-000000000000");
    private static final UUID HIGH = UUID.fromString("f0000000-0000-0000-0000-000000000000");

    private final UUID orderId = UUID.randomUUID();
    private ReservationRepositoryPort reservationRepository;
    private StockReservationPort stock;
    private RestockReservationService service;

    @BeforeEach
    void setUp() {
        reservationRepository = mock(ReservationRepositoryPort.class);
        stock = mock(StockReservationPort.class);
        service = new RestockReservationService(reservationRepository, stock);
        when(stock.restock(any(), anyInt(), any())).thenReturn(true);
    }

    @Test
    void restock_putsEveryLineBack_inSkuOrder_andMarksTheHoldReturned() {
        when(reservationRepository.findByOrderId(orderId)).thenReturn(Optional.of(sold()));

        service.restock(orderId);

        InOrder order = inOrder(stock, reservationRepository);
        order.verify(stock).restock(LOW, 2, orderId);
        order.verify(stock).restock(HIGH, 1, orderId);
        ArgumentCaptor<Reservation> saved = ArgumentCaptor.forClass(Reservation.class);
        order.verify(reservationRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(ReservationStatus.RETURNED);
    }

    @Test
    void restock_twice_isRefused_beforeTouchingStock() {
        Reservation returned = sold();
        returned.returnToStock();
        when(reservationRepository.findByOrderId(orderId)).thenReturn(Optional.of(returned));

        assertThatThrownBy(() -> service.restock(orderId))
                .isInstanceOf(ReservationNotCommittedException.class);
        verifyNoInteractions(stock);
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void restock_withoutHold_isAProgrammingError() {
        when(reservationRepository.findByOrderId(orderId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.restock(orderId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(orderId.toString());
        verifyNoInteractions(stock);
    }

    @Test
    void restock_ofASkuWithoutStockItem_failsSoTheTransactionRollsBack() {
        when(reservationRepository.findByOrderId(orderId)).thenReturn(Optional.of(sold()));
        when(stock.restock(HIGH, 1, orderId)).thenReturn(false);

        assertThatThrownBy(() -> service.restock(orderId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(HIGH.toString());
        verify(reservationRepository, never()).save(any());
    }

    /** Units only come back if the order is really cancelled: never on a transaction of its own. */
    @Test
    void runsOnlyInsideTheCallersTransaction() throws Exception {
        Transactional tx =
                RestockReservationService.class
                        .getMethod("restock", UUID.class)
                        .getAnnotation(Transactional.class);

        assertThat(tx.propagation()).isEqualTo(Propagation.MANDATORY);
    }

    private Reservation sold() {
        Reservation reservation =
                Reservation.create(
                        orderId,
                        List.of(new ReservationLine(HIGH, 1), new ReservationLine(LOW, 2)),
                        Instant.parse("2026-12-11T10:00:00Z"),
                        Duration.ofMinutes(15));
        reservation.commit();
        return reservation;
    }
}

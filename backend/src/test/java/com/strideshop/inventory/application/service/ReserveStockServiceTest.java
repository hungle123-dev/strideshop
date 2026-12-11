package com.strideshop.inventory.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.strideshop.inventory.application.dto.ReserveStockCommand;
import com.strideshop.inventory.application.dto.ReserveStockCommand.Line;
import com.strideshop.inventory.application.port.driven.StockItemRepositoryPort;
import com.strideshop.inventory.application.port.driven.StockReservationPort;
import com.strideshop.inventory.domain.exception.StockShortageException;
import com.strideshop.inventory.domain.exception.StockShortageException.Shortage;
import com.strideshop.inventory.domain.model.StockItem;

class ReserveStockServiceTest {

    // String order (= PostgreSQL uuid order): LOW < MID < HIGH.
    private static final UUID LOW = UUID.fromString("10000000-0000-0000-0000-000000000000");
    private static final UUID MID = UUID.fromString("80000000-0000-0000-0000-000000000000");
    private static final UUID HIGH = UUID.fromString("f0000000-0000-0000-0000-000000000000");

    private final UUID orderId = UUID.randomUUID();
    private StockReservationPort reservations;
    private StockItemRepositoryPort stockItems;
    private ReserveStockService service;

    @BeforeEach
    void setUp() {
        reservations = mock(StockReservationPort.class);
        stockItems = mock(StockItemRepositoryPort.class);
        service = new ReserveStockService(reservations, stockItems);
        when(reservations.tryReserve(any(), anyInt(), any())).thenReturn(true);
    }

    @Test
    void reserve_locksSkusInAscendingOrder_andMergesDuplicates() {
        service.reserve(
                new ReserveStockCommand(
                        orderId, List.of(new Line(HIGH, 1), new Line(LOW, 2), new Line(HIGH, 3))));

        InOrder order = inOrder(reservations);
        order.verify(reservations).tryReserve(LOW, 2, orderId);
        order.verify(reservations).tryReserve(HIGH, 4, orderId);
        order.verifyNoMoreInteractions();
        verifyNoInteractions(stockItems);
    }

    @Test
    void reserve_withShortLines_triesEveryLine_andReportsAllShortages() {
        when(reservations.tryReserve(LOW, 5, orderId)).thenReturn(false);
        when(reservations.tryReserve(HIGH, 1, orderId)).thenReturn(false);
        when(stockItems.findBySkuId(LOW)).thenReturn(Optional.of(StockItem.of(LOW, 3)));
        when(stockItems.findBySkuId(HIGH)).thenReturn(Optional.empty());

        assertThatThrownBy(
                        () ->
                                service.reserve(
                                        new ReserveStockCommand(
                                                orderId,
                                                List.of(
                                                        new Line(HIGH, 1),
                                                        new Line(MID, 1),
                                                        new Line(LOW, 5)))))
                .isInstanceOfSatisfying(
                        StockShortageException.class,
                        e ->
                                assertThat(e.getShortages())
                                        .containsExactly(
                                                new Shortage(LOW, 5, 3), new Shortage(HIGH, 1, 0)));
        InOrder order = inOrder(reservations);
        order.verify(reservations).tryReserve(LOW, 5, orderId);
        order.verify(reservations).tryReserve(MID, 1, orderId);
        order.verify(reservations).tryReserve(HIGH, 1, orderId);
    }

    @Test
    void reserve_withoutLines_isRejected() {
        assertThatThrownBy(() -> service.reserve(new ReserveStockCommand(orderId, List.of())))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(reservations);
    }

    @Test
    void reserve_withoutOrder_isRejected() {
        assertThatThrownBy(
                        () ->
                                service.reserve(
                                        new ReserveStockCommand(null, List.of(new Line(LOW, 1)))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void reserve_withNonPositiveQuantity_isRejected() {
        assertThatThrownBy(
                        () ->
                                service.reserve(
                                        new ReserveStockCommand(
                                                orderId, List.of(new Line(LOW, 0)))))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(reservations);
    }
}

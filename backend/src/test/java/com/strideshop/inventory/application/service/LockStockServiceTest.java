package com.strideshop.inventory.application.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.inventory.application.port.driven.StockReservationPort;

/** ORD-07 (REV-02): lock several SKUs at once, each row once; the adapter orders the locks. */
class LockStockServiceTest {

    private final StockReservationPort stock = mock(StockReservationPort.class);
    private final LockStockService service = new LockStockService(stock);

    @Test
    void locksEachSkuOnce() {
        UUID a = UUID.fromString("00000000-0000-4000-8000-00000000000a");
        UUID b = UUID.fromString("00000000-0000-4000-8000-00000000000b");

        service.lock(List.of(b, a, b));

        verify(stock).lock(List.of(b, a));
    }

    @Test
    void nothingToLock_doesNotQuery() {
        service.lock(List.of());

        verifyNoInteractions(stock);
    }
}

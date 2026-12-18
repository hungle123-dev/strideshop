package com.strideshop.inventory.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.inventory.application.dto.StockCheckView;
import com.strideshop.inventory.application.dto.StockCheckView.Coverage;
import com.strideshop.inventory.application.port.driven.StockItemRepositoryPort;
import com.strideshop.inventory.domain.model.StockItem;

class CheckStockServiceTest {

    private final StockItemRepositoryPort stockItems = mock(StockItemRepositoryPort.class);
    private final CheckStockService service = new CheckStockService(stockItems);

    @Test
    void coverageOf_answersEverySku_inRequestOrder_withOneRead() {
        UUID enough = UUID.randomUUID();
        UUID short_ = UUID.randomUUID();
        UUID allReserved = UUID.randomUUID();
        UUID unknown = UUID.randomUUID();
        Map<UUID, Integer> asked = new LinkedHashMap<>();
        asked.put(unknown, 1);
        asked.put(enough, 2);
        asked.put(short_, 3);
        asked.put(allReserved, 1);
        when(stockItems.findBySkuIds(any()))
                .thenReturn(
                        List.of(
                                StockItem.of(enough, 2),
                                StockItem.of(short_, 2),
                                StockItem.builder()
                                        .skuId(allReserved)
                                        .onHand(2)
                                        .reserved(2)
                                        .build()));

        assertThat(service.coverageOf(asked))
                .containsExactly(
                        Map.entry(unknown, new StockCheckView(Coverage.OUT, 0)),
                        Map.entry(enough, new StockCheckView(Coverage.IN_STOCK, 2)),
                        Map.entry(short_, new StockCheckView(Coverage.SHORT, 2)),
                        Map.entry(allReserved, new StockCheckView(Coverage.OUT, 0)));
        verify(stockItems).findBySkuIds(asked.keySet());
    }

    @Test
    void coverageOf_nothing_doesNotReadTheStock() {
        assertThat(service.coverageOf(Map.of())).isEmpty();
        verifyNoInteractions(stockItems);
    }
}

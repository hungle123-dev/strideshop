package com.strideshop.inventory.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.strideshop.inventory.application.dto.Availability;
import com.strideshop.inventory.application.port.driven.StockItemRepositoryPort;
import com.strideshop.inventory.domain.model.StockItem;

class GetAvailabilityServiceTest {

    private final StockItemRepositoryPort stockItems = mock(StockItemRepositoryPort.class);
    private final GetAvailabilityService service = new GetAvailabilityService(stockItems);

    @ParameterizedTest
    @CsvSource({"4,10,0,LOW", "5,2,0,IN_STOCK", "5,2,1,LOW", "6,1,0,LOW", "1,1,1,OUT"})
    void colorwayUsesAvailablePairsAndDistinctSizes(
            int sizes, int onHand, int reserved, Availability expected) {
        var stock =
                IntStream.range(0, sizes)
                        .mapToObj(
                                i ->
                                        StockItem.builder()
                                                .skuId(UUID.randomUUID())
                                                .onHand(onHand)
                                                .reserved(i == 0 ? reserved : 0)
                                                .build())
                        .toList();
        var ids = stock.stream().map(StockItem::getSkuId).toList();
        when(stockItems.findBySkuIds(ids)).thenReturn(stock);
        assertThat(service.forColorway(ids).values()).containsOnly(expected);
    }

    @Test
    void levelsOf_answersEverySku_inRequestOrder() {
        UUID inStock = UUID.randomUUID();
        UUID allReserved = UUID.randomUUID();
        UUID unknown = UUID.randomUUID();
        StockItem reservedOut =
                StockItem.builder().skuId(allReserved).onHand(2).reserved(2).build();
        List<UUID> asked = List.of(unknown, inStock, allReserved);
        when(stockItems.findBySkuIds(asked))
                .thenReturn(List.of(StockItem.of(inStock, 1), reservedOut));

        assertThat(service.levelsOf(asked))
                .containsExactly(
                        Map.entry(unknown, Availability.OUT),
                        Map.entry(inStock, Availability.IN_STOCK),
                        Map.entry(allReserved, Availability.OUT));
    }
}

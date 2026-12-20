package com.strideshop.inventory.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.domain.model.StockLevel;

class ColorwayStockTest {

    /** {@code sizes} cỡ, mỗi cỡ {@code pairs} đôi khả dụng. */
    private static List<StockItem> stock(int sizes, int pairs) {
        return IntStream.range(0, sizes)
                .mapToObj(i -> StockItem.of(UUID.randomUUID(), pairs))
                .toList();
    }

    private static List<UUID> ids(List<StockItem> stock) {
        return stock.stream().map(StockItem::getSkuId).toList();
    }

    // FR-CAT-06: dưới 5 cỡ còn hàng hoặc dưới 10 đôi thì sắp hết; biên 5 cỡ và 10 đôi là còn nhiều
    @ParameterizedTest(name = "{0} cỡ × {1} đôi → {2}")
    @CsvSource({"4, 10, LOW", "5, 2, IN_STOCK", "5, 1, LOW", "10, 1, IN_STOCK", "1, 100, LOW"})
    void lowIsDecidedForTheWholeColorway(int sizes, int pairs, StockLevel expected) {
        List<StockItem> stock = stock(sizes, pairs);

        assertThat(ColorwayStock.levels(ids(stock), stock).values()).containsOnly(expected);
    }

    @Test
    void reservedPairsDoNotCount() {
        List<StockItem> stock =
                IntStream.range(0, 5)
                        .mapToObj(
                                i ->
                                        StockItem.builder()
                                                .skuId(UUID.randomUUID())
                                                .onHand(2)
                                                .reserved(i == 0 ? 1 : 0)
                                                .build())
                        .toList();

        assertThat(ColorwayStock.levels(ids(stock), stock).values()).containsOnly(StockLevel.LOW);
    }

    @Test
    void soldOutAndMissingSizesStayOut_inRequestOrder() {
        List<StockItem> plenty = stock(5, 3);
        UUID soldOut = UUID.randomUUID();
        UUID noRow = UUID.randomUUID();
        List<UUID> asked =
                List.of(noRow, plenty.get(0).getSkuId(), soldOut, plenty.get(1).getSkuId());
        List<UUID> all = Stream.concat(asked.stream(), ids(plenty).stream().skip(2)).toList();
        List<StockItem> rows =
                Stream.concat(
                                plenty.stream(),
                                Stream.of(
                                        StockItem.builder()
                                                .skuId(soldOut)
                                                .onHand(2)
                                                .reserved(2)
                                                .build()))
                        .toList();

        Map<UUID, StockLevel> levels = ColorwayStock.levels(all, rows);

        assertThat(levels.keySet()).containsExactlyElementsOf(all);
        assertThat(levels.get(noRow)).isEqualTo(StockLevel.OUT);
        assertThat(levels.get(soldOut)).isEqualTo(StockLevel.OUT);
        assertThat(levels.get(plenty.get(0).getSkuId())).isEqualTo(StockLevel.IN_STOCK);
    }

    @Test
    void stockOfSizesNotAskedFor_isIgnored() {
        List<StockItem> asked = stock(4, 5);
        List<StockItem> rows = Stream.concat(asked.stream(), stock(1, 50).stream()).toList();

        assertThat(ColorwayStock.levels(ids(asked), rows).values()).containsOnly(StockLevel.LOW);
    }

    @Test
    void nullInputs_areRejected() {
        assertThatThrownBy(() -> ColorwayStock.levels(null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ColorwayStock.levels(List.of(), null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

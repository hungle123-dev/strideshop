package com.strideshop.inventory.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.support.IntegrationTest;

@IntegrationTest
@Transactional
class StockItemPersistenceAdapterIT {

    @Autowired StockItemPersistenceAdapter adapter;

    @Test
    void save_thenFind_returnsSameQuantities() {
        UUID sku = UUID.randomUUID();
        StockItem item = StockItem.builder().skuId(sku).onHand(7).reserved(2).build();

        adapter.save(item);

        assertThat(adapter.findBySkuId(sku))
                .get()
                .satisfies(
                        stored -> {
                            assertThat(stored.getOnHand()).isEqualTo(7);
                            assertThat(stored.getReserved()).isEqualTo(2);
                        });
    }

    @Test
    void save_existing_overwritesQuantities() {
        UUID sku = UUID.randomUUID();
        adapter.save(StockItem.of(sku, 3));

        StockItem stored = adapter.findBySkuId(sku).orElseThrow();
        stored.restock(5);
        adapter.save(stored);

        assertThat(adapter.findBySkuId(sku)).get().extracting(StockItem::getOnHand).isEqualTo(8);
    }

    @Test
    void findBySkuIds_skipsUnknownSkus() {
        UUID known = UUID.randomUUID();
        adapter.save(StockItem.of(known, 1));

        assertThat(adapter.findBySkuIds(List.of(known, UUID.randomUUID())))
                .extracting(StockItem::getSkuId)
                .containsExactly(known);
        assertThat(adapter.findBySkuId(UUID.randomUUID())).isEmpty();
    }
}

package com.strideshop.inventory.infrastructure.persistence.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Bảng {@code inventory.stock_item}. Giữ hàng không đi qua entity này mà qua UPDATE có điều kiện.
 */
@Entity
@Table(name = "stock_item", schema = "inventory")
@Getter
@Setter
@NoArgsConstructor
public class StockItemJpaEntity {

    @Id
    @Column(name = "sku_id")
    private UUID skuId;

    /** Câu UPDATE giữ hàng cũng tăng version, nên ghi đè bằng JPA sau đó sẽ bị phát hiện. */
    @Version private Long version;

    @Column(name = "on_hand", nullable = false)
    private int onHand;

    @Column(name = "reserved", nullable = false)
    private int reserved;
}

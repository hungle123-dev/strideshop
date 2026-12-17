package com.strideshop.catalog.infrastructure.adapter;

import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.catalog.application.port.driven.ColorwaySalesPort;

import lombok.RequiredArgsConstructor;

/**
 * {@code catalog.colorway.sold_count}: cộng thẳng ở DB, nên hai đơn cùng lúc không ghi đè số của
 * nhau. Không qua aggregate {@code Product}: bán một đôi không phải là sửa sản phẩm, không được làm
 * admin đang sửa bị báo xung đột {@code version}.
 */
@Component
@RequiredArgsConstructor
public class ColorwaySalesJdbcAdapter implements ColorwaySalesPort {

    private static final String COLORWAY_OF_SKU =
            "SELECT id, colorway_id FROM catalog.sku WHERE id IN (:ids)";

    private static final String ADD =
            """
            UPDATE catalog.colorway SET sold_count = GREATEST(0, sold_count + :quantity)
            WHERE id = :id
            """;

    private final JdbcClient jdbc;

    @Override
    public void add(Map<UUID, Integer> quantityBySku) {
        if (quantityBySku.isEmpty()) {
            return;
        }
        // TreeMap: mọi transaction khóa phối màu theo cùng một thứ tự, nên không deadlock nhau.
        Map<UUID, Integer> byColorway = new TreeMap<>();
        jdbc.sql(COLORWAY_OF_SKU)
                .param("ids", quantityBySku.keySet())
                .query(
                        rs -> {
                            byColorway.merge(
                                    rs.getObject("colorway_id", UUID.class),
                                    quantityBySku.get(rs.getObject("id", UUID.class)),
                                    Integer::sum);
                        });
        byColorway.forEach(
                (id, quantity) ->
                        jdbc.sql(ADD).param("id", id).param("quantity", quantity).update());
    }
}

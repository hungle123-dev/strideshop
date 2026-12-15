package com.strideshop.inventory.infrastructure.adapter;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.port.driven.StockReservationPort;

import lombok.RequiredArgsConstructor;

/**
 * Giữ hàng bằng UPDATE có điều kiện (ADR-0005, docs/05 §5): kiểm tra "còn đủ hàng" và cộng {@code
 * reserved} trong cùng một câu lệnh, PostgreSQL khoá dòng tới hết transaction. Request đến sau chờ
 * khoá rồi kiểm tra lại điều kiện trên giá trị mới, nên không thể bán quá số có.
 */
@Component
@RequiredArgsConstructor
public class StockReservationJdbcAdapter implements StockReservationPort {

    private static final String RESERVE =
            """
            UPDATE inventory.stock_item
            SET reserved = reserved + :qty, version = version + 1
            WHERE sku_id = :skuId AND on_hand - reserved >= :qty
            """;

    private static final String RECORD_MOVEMENT =
            """
            INSERT INTO inventory.inventory_movement
              (sku_id, delta_on_hand, delta_reserved, reason, ref_id)
            VALUES (:skuId, 0, :qty, 'RESERVE', :orderId)
            """;

    private static final String COMMIT =
            """
            UPDATE inventory.stock_item
            SET on_hand = on_hand - :qty, reserved = reserved - :qty, version = version + 1
            WHERE sku_id = :skuId AND reserved >= :qty
            """;

    private static final String RECORD_COMMIT =
            """
            INSERT INTO inventory.inventory_movement
              (sku_id, delta_on_hand, delta_reserved, reason, ref_id)
            VALUES (:skuId, -:qty, -:qty, 'COMMIT', :orderId)
            """;

    private static final String RELEASE =
            """
            UPDATE inventory.stock_item
            SET reserved = reserved - :qty, version = version + 1
            WHERE sku_id = :skuId AND reserved >= :qty
            """;

    private static final String RECORD_RELEASE =
            """
            INSERT INTO inventory.inventory_movement
              (sku_id, delta_on_hand, delta_reserved, reason, ref_id)
            VALUES (:skuId, 0, -:qty, 'RELEASE', :orderId)
            """;

    private static final String RESTOCK =
            """
            UPDATE inventory.stock_item
            SET on_hand = on_hand + :qty, version = version + 1
            WHERE sku_id = :skuId
            """;

    private static final String RECORD_RESTOCK =
            """
            INSERT INTO inventory.inventory_movement
              (sku_id, delta_on_hand, delta_reserved, reason, ref_id)
            VALUES (:skuId, :qty, 0, 'RESTOCK', :orderId)
            """;

    // ORDER BY trước FOR UPDATE: PostgreSQL sắp rồi mới khóa (LockRows trên Sort), nên dòng bị
    // khóa theo thứ tự sku_id, đúng thứ tự Reservation dùng (UUID so theo chuỗi).
    private static final String LOCK =
            """
            SELECT sku_id FROM inventory.stock_item
            WHERE sku_id IN (:skuIds)
            ORDER BY sku_id
            FOR UPDATE
            """;

    private final JdbcClient jdbc;

    /** Bắt buộc chạy trong transaction của service: dòng phải còn khoá tới khi cả đơn xong. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean tryReserve(UUID skuId, int quantity, UUID orderId) {
        int updated = jdbc.sql(RESERVE).param("qty", quantity).param("skuId", skuId).update();
        if (updated == 0) {
            return false;
        }
        jdbc.sql(RECORD_MOVEMENT)
                .param("skuId", skuId)
                .param("qty", quantity)
                .param("orderId", orderId)
                .update();
        return true;
    }

    /** {@code reserved >= qty} kéo theo {@code on_hand >= qty} vì {@code on_hand >= reserved}. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean commit(UUID skuId, int quantity, UUID orderId) {
        int updated = jdbc.sql(COMMIT).param("qty", quantity).param("skuId", skuId).update();
        if (updated == 0) {
            return false;
        }
        jdbc.sql(RECORD_COMMIT)
                .param("skuId", skuId)
                .param("qty", quantity)
                .param("orderId", orderId)
                .update();
        return true;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void lock(List<UUID> skuIds) {
        jdbc.sql(LOCK).param("skuIds", skuIds).query(UUID.class).list();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean release(UUID skuId, int quantity, UUID orderId) {
        int updated = jdbc.sql(RELEASE).param("qty", quantity).param("skuId", skuId).update();
        if (updated == 0) {
            return false;
        }
        jdbc.sql(RECORD_RELEASE)
                .param("skuId", skuId)
                .param("qty", quantity)
                .param("orderId", orderId)
                .update();
        return true;
    }

    /** Cộng thêm thì không thể làm hỏng {@code on_hand - reserved >= 0}: không cần điều kiện. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean restock(UUID skuId, int quantity, UUID orderId) {
        int updated = jdbc.sql(RESTOCK).param("qty", quantity).param("skuId", skuId).update();
        if (updated == 0) {
            return false;
        }
        jdbc.sql(RECORD_RESTOCK)
                .param("skuId", skuId)
                .param("qty", quantity)
                .param("orderId", orderId)
                .update();
        return true;
    }
}

package com.strideshop.inventory.infrastructure.adapter;

import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.port.driven.StockAdjustmentPort;
import com.strideshop.inventory.domain.model.StockAdjustment;
import com.strideshop.inventory.domain.model.StockItem;

import lombok.RequiredArgsConstructor;

/**
 * Chỉnh kho bằng một câu UPDATE có điều kiện, cùng cách với {@link StockReservationJdbcAdapter} (M5
 * plan D-10). Không đọc số ra, tính, rồi ghi lại: giữa lúc đọc và lúc ghi có thể có khách vừa giữ
 * hàng, và lần ghi đó sẽ xóa mất hoặc vượt quá phần của họ.
 */
@Component
@RequiredArgsConstructor
public class StockAdjustmentJdbcAdapter implements StockAdjustmentPort {

    /*
     * PostgreSQL khóa dòng của SKU rồi mới xét WHERE. Đang có khách giữ hàng trên dòng này thì câu
     * lệnh chờ họ commit, rồi xét lại WHERE trên số mới nhất. Vì vậy "còn đủ không" và "trừ đi"
     * không bao giờ bị chen ngang.
     *
     * Điều kiện: sau khi đổi, kho vẫn đủ cho số đang giữ. Với delta âm, nó là "hàng trống đủ để
     * bớt"; với delta dương, nó luôn đúng.
     *
     * RETURNING trả số vừa ghi, khỏi đọc thêm lần nữa. 0 dòng = không đổi gì.
     */
    private static final String ADJUST =
            """
            UPDATE inventory.stock_item
            SET on_hand = on_hand + :delta, version = version + 1
            WHERE sku_id = :skuId AND on_hand + :delta >= reserved
            RETURNING on_hand, reserved
            """;

    private static final String RECORD =
            """
            INSERT INTO inventory.inventory_movement
              (sku_id, delta_on_hand, delta_reserved, reason, actor, note)
            VALUES (:skuId, :delta, 0, :reason, :actor, :note)
            """;

    private final JdbcClient jdbc;

    /** Bắt buộc chạy trong transaction của service: số tồn và dòng sổ cùng có hoặc cùng không. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<StockItem> adjust(StockAdjustment adjustment, UUID adminId) {
        UUID skuId = adjustment.getSkuId();
        Optional<StockItem> adjusted =
                jdbc.sql(ADJUST)
                        .param("delta", adjustment.getDelta())
                        .param("skuId", skuId)
                        .query(
                                (rs, row) ->
                                        StockItem.builder()
                                                .skuId(skuId)
                                                .onHand(rs.getInt("on_hand"))
                                                .reserved(rs.getInt("reserved"))
                                                .build())
                        .optional();
        if (adjusted.isPresent()) {
            jdbc.sql(RECORD)
                    .param("skuId", skuId)
                    .param("delta", adjustment.getDelta())
                    .param("reason", adjustment.getReason().name())
                    .param("actor", adminId.toString())
                    .param("note", adjustment.getNote())
                    .update();
        }
        return adjusted;
    }
}

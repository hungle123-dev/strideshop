package com.strideshop.cart.infrastructure.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.cart.application.port.driven.WishlistRepositoryPort;
import com.strideshop.cart.domain.model.Wishlist;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class WishlistJdbcAdapter implements WishlistRepositoryPort {
    private final JdbcClient jdbc;

    @Override
    public Wishlist load(UUID accountId) {
        List<String> codes =
                jdbc.sql(
                                """
                                SELECT colorway_code FROM cart.wishlist_item
                                WHERE account_id = ? ORDER BY saved_at DESC, colorway_code
                                """)
                        .param(accountId)
                        .query(String.class)
                        .list();
        return Wishlist.builder().accountId(accountId).colorwayCodes(codes).build();
    }

    @Override
    public void insert(UUID accountId, List<String> codes, Instant now) {
        // Cùng mã gửi tới từ hai tab: khóa chính chọn một lần ghi. Lấy khóa theo cùng thứ tự.
        jdbc.sql(
                        """
                        INSERT INTO cart.wishlist_item (account_id, colorway_code, saved_at)
                        SELECT :account, code, :now FROM unnest(CAST(:codes AS text[])) AS item(code)
                        ORDER BY code ON CONFLICT DO NOTHING
                        """)
                .param("account", accountId)
                .param("codes", codes.toArray(String[]::new))
                .param("now", Timestamp.from(now))
                .update();
    }

    @Override
    public void delete(UUID accountId, String code) {
        jdbc.sql("DELETE FROM cart.wishlist_item WHERE account_id = ? AND colorway_code = ?")
                .params(accountId, code)
                .update();
    }
}

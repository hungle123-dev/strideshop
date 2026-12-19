package com.strideshop.cart.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.dto.CartOwner;
import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.dto.MergeCartCommand;
import com.strideshop.cart.application.dto.MergedCartView;
import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.application.port.driven.MergedCartsPort;
import com.strideshop.cart.domain.model.Cart;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Một lần thử gộp giỏ, trong <b>một transaction</b> (M4 plan D-6). Bên gọi là {@link
 * MergeCartService}, thử lại khi thua một request khác.
 *
 * <p>Cộng vào giỏ tài khoản và xóa giỏ vãng lai phải cùng thành công hoặc cùng không. Nhờ vậy "giỏ
 * vãng lai còn hay mất" chính là dấu đã gộp hay chưa, không cần ghi nhớ gì thêm: gộp rồi thì lần
 * sau không tìm thấy giỏ đó và không có gì để cộng.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CartMerger {

    private final CartRepositoryPort carts;
    private final MergedCartsPort mergedCarts;
    private final CartFinder finder;
    private final CartViewAssembler assembler;
    private final Clock clock;

    @Transactional
    public MergedCartView merge(MergeCartCommand command) {
        Instant now = Instant.now(clock);
        // Giỏ đã có chủ (kể cả là chính khách này, từ lần gộp trước) thì CartFinder không trả về.
        Cart guest = finder.find(CartOwner.guest(command.guestCartId())).orElse(null);
        Cart mine = carts.findByCustomerId(command.customerId()).orElse(null);

        if (guest == null) {
            return view(mine, List.of());
        }
        if (mine == null) {
            guest.claimBy(command.customerId(), now);
            log.info("cart.claimed id={}", guest.getId());
            return view(carts.save(guest), List.of());
        }
        List<UUID> capped = mine.mergeFrom(guest, now);
        carts.delete(guest);
        // REV-08: đơn chưa trả đặt từ giỏ vừa xóa mà kết thúc sau này thì hàng về giỏ này.
        mergedCarts.record(guest.getId(), command.customerId(), now);
        log.info("cart.merged from={} into={}", guest.getId(), mine.getId());
        return view(carts.save(mine), capped);
    }

    private MergedCartView view(Cart cart, List<UUID> capped) {
        return new MergedCartView(cart == null ? CartView.empty() : assembler.toView(cart), capped);
    }
}

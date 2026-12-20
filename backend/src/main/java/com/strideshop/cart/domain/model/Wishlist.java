package com.strideshop.cart.domain.model;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.util.Preconditions;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Một danh sách mỗi tài khoản. Giữ mã phối màu kể cả khi hàng không còn bán. */
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Wishlist extends AggregateRoot<UUID> {
    @Getter private UUID id;
    private final Set<String> codes = new LinkedHashSet<>();

    @Builder
    private static Wishlist rehydrate(UUID accountId, Collection<String> colorwayCodes) {
        Wishlist wishlist = new Wishlist();
        wishlist.id = accountId;
        wishlist.codes.addAll(colorwayCodes);
        return wishlist;
    }

    public List<String> colorwayCodes() {
        return List.copyOf(codes);
    }

    /** Gộp không đổi thứ tự các mục cũ. Chỉ ghi phần mới, không ghi đè thay đổi ở tab khác. */
    public List<String> merge(Collection<String> incoming) {
        Preconditions.requireNonNull(incoming, "incoming");
        incoming.forEach(code -> Preconditions.requireNotBlank(code, "colorwayCode"));
        return incoming.stream().filter(codes::add).toList();
    }

    public boolean remove(String code) {
        return codes.remove(Preconditions.requireNotBlank(code, "colorwayCode"));
    }
}

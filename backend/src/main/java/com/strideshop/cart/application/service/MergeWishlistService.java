package com.strideshop.cart.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.dto.MergeWishlistCommand;
import com.strideshop.cart.application.port.driven.WishlistRepositoryPort;
import com.strideshop.cart.application.port.driving.MergeWishlistUseCase;
import com.strideshop.cart.domain.model.Wishlist;
import com.strideshop.catalog.application.port.driving.ProductQueryUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class MergeWishlistService implements MergeWishlistUseCase {

    private final WishlistRepositoryPort lists;
    private final ProductQueryUseCase catalog;
    private final Clock clock;

    @Override
    @Transactional
    public void execute(MergeWishlistCommand command) {
        Wishlist list = lists.load(command.accountId());
        // Khách có thể đã lưu từ trước khi shop ngừng bán. Bỏ mã lạ và sản phẩm nháp.
        List<String> added = list.merge(catalog.releasedCodes(command.colorwayCodes()));
        if (!added.isEmpty()) lists.insert(list.getId(), added, Instant.now(clock));
        log.info(
                "wishlist.merge requested={} candidates={}",
                command.colorwayCodes().size(),
                added.size());
    }
}

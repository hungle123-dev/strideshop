package com.strideshop.cart.application.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.cart.application.dto.MergeWishlistCommand;
import com.strideshop.cart.application.dto.WishlistItemCommand;
import com.strideshop.cart.application.port.driven.WishlistRepositoryPort;
import com.strideshop.cart.domain.model.Wishlist;
import com.strideshop.catalog.application.port.driving.ProductQueryUseCase;

class WishlistServicesTest {
    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-20T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private final WishlistRepositoryPort lists = mock(WishlistRepositoryPort.class);
    private final ProductQueryUseCase catalog = mock(ProductQueryUseCase.class);

    @Test
    void repeatedPut_doesNotRevalidateOrResaveAWithdrawnCode() {
        when(lists.load(ACCOUNT)).thenReturn(saved());
        new AddWishlistItemService(lists, catalog, CLOCK)
                .execute(new WishlistItemCommand(ACCOUNT, "EVO1"));

        verifyNoInteractions(catalog);
        verify(lists).load(ACCOUNT);
        verifyNoMoreInteractions(lists);
    }

    @Test
    void merge_writesOnlyPreviouslyReleasedNewCodes() {
        List<String> guest = List.of("EVO1", "EVO2", "EVO2", "DRAFT");
        when(lists.load(ACCOUNT)).thenReturn(saved());
        when(catalog.releasedCodes(guest)).thenReturn(List.of("EVO1", "EVO2"));

        new MergeWishlistService(lists, catalog, CLOCK)
                .execute(new MergeWishlistCommand(ACCOUNT, guest));

        verify(lists).insert(ACCOUNT, List.of("EVO2"), NOW);
    }

    private Wishlist saved() {
        return Wishlist.builder().accountId(ACCOUNT).colorwayCodes(List.of("EVO1")).build();
    }
}

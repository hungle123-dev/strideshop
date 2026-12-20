package com.strideshop.cart.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.security.Principal;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.strideshop.cart.application.dto.MergeWishlistCommand;
import com.strideshop.cart.application.dto.WishlistItemCommand;
import com.strideshop.cart.application.dto.WishlistView;
import com.strideshop.cart.application.port.driving.AddWishlistItemUseCase;
import com.strideshop.cart.application.port.driving.MergeWishlistUseCase;
import com.strideshop.cart.application.port.driving.RemoveWishlistItemUseCase;
import com.strideshop.cart.application.port.driving.WishlistQueryUseCase;

@WebMvcTest(WishlistController.class)
class WishlistControllerTest {
    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final Principal CALLER = ACCOUNT::toString;
    private static final String URI = "/api/v1/me/wishlist";

    @Autowired MockMvcTester mvc;
    @MockitoBean WishlistQueryUseCase query;
    @MockitoBean AddWishlistItemUseCase add;
    @MockitoBean RemoveWishlistItemUseCase remove;
    @MockitoBean MergeWishlistUseCase merge;

    @Test
    void get_preservesOrderAndPreventsCaching() {
        when(query.get(ACCOUNT)).thenReturn(new WishlistView(List.of("EVO2", "EVO1")));

        var result = mvc.get().uri(URI).principal(CALLER).exchange();

        assertThat(result)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data.colorwayCodes")
                .asArray()
                .containsExactly("EVO2", "EVO1");
        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    }

    @Test
    void write_usesTheAuthenticatedAccount() {
        var item = new WishlistItemCommand(ACCOUNT, "EVO1");

        assertThat(mvc.put().uri(URI + "/EVO1").principal(CALLER)).hasStatus(204);
        assertThat(mvc.delete().uri(URI + "/EVO1").principal(CALLER)).hasStatus(204);
        assertThat(
                        mvc.post()
                                .uri(URI + "/merge")
                                .principal(CALLER)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"colorwayCodes\":[\"EVO2\"]}"))
                .hasStatus(204);

        verify(add).execute(item);
        verify(remove).execute(item);
        verify(merge).execute(new MergeWishlistCommand(ACCOUNT, List.of("EVO2")));
    }

    @Test
    void merge_rejectsEmptyAndOversizedBatches() {
        String tooMany = String.join(",", Collections.nCopies(101, "\"EVO1\""));
        for (String codes : List.of("", tooMany)) {
            assertThat(
                            mvc.post()
                                    .uri(URI + "/merge")
                                    .principal(CALLER)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"colorwayCodes\":[" + codes + "]}"))
                    .hasStatus(400);
        }
        verifyNoInteractions(merge);
    }
}

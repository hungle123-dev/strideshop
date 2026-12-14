package com.strideshop.common.web.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class UIPageResponseTest {

    @Test
    void pagesAreNumberedFromOne_andContentIsTheMappedOne() {
        var page = new PageImpl<>(List.of(1, 2), PageRequest.of(1, 2), 5);

        assertThat(UIPageResponse.from(List.of("1", "2"), page))
                .isEqualTo(new UIPageResponse<>(2, 2, 5, 3, 2, List.of("1", "2")));
    }

    @Test
    void uiApiResponse_wrapsData() {
        assertThat(UIApiResponse.of("x").data()).isEqualTo("x");
    }
}

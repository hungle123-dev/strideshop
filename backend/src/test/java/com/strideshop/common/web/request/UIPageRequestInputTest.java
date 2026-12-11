package com.strideshop.common.web.request;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class UIPageRequestInputTest {

    @ParameterizedTest(name = "page={0}, size={1} → page={2}, size={3}")
    @CsvSource({
        "1, 48, 0, 48",
        "3, 10, 2, 10",
        "0, 48, 0, 48",
        "-5, 48, 0, 48",
        "1, 96, 0, 96",
        "1, 97, 0, 96",
        "1, 500, 0, 96",
        "1, 0, 0, 20",
        "1, -1, 0, 20"
    })
    void of_convertsToZeroBasedAndClampsSize(
            int page, int size, int expectedPage, int expectedSize) {
        UIPageRequestInput input = UIPageRequestInput.of(page, size);

        assertThat(input.getPage()).isEqualTo(expectedPage);
        assertThat(input.getSize()).isEqualTo(expectedSize);
    }
}

package com.strideshop.search.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.strideshop.search.application.port.driven.SearchIndexWritePort;

class RefreshSearchIndexServiceTest {

    private final SearchIndexWritePort index = mock(SearchIndexWritePort.class);
    private final RefreshSearchIndexService service = new RefreshSearchIndexService(index);

    @Test
    void refresh_returnsHowManyRowsChanged() {
        when(index.rebuild()).thenReturn(3, 0);

        assertThat(service.refresh()).isEqualTo(3);
        assertThat(service.refresh()).isZero();
    }
}

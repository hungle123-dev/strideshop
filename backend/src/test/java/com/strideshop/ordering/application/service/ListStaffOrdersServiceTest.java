package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.application.dto.StaffOrderFilter;
import com.strideshop.ordering.application.dto.StaffOrderSummaryView;
import com.strideshop.ordering.application.port.driven.StaffOrderReadPort;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;

class ListStaffOrdersServiceTest {

    private static final StaffOrderFilter PAID_TODAY =
            new StaffOrderFilter(
                    OrderStatus.PAID, LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 16));

    private final StaffOrderReadPort port = mock(StaffOrderReadPort.class);
    private final ListStaffOrdersService service = new ListStaffOrdersService(port);

    @Test
    void returnsTheRequestedPage_withTheTotal() {
        StaffOrderSummaryView row =
                new StaffOrderSummaryView(
                        "SS-2026-000033",
                        OrderStatus.PAID,
                        PaymentMethod.CARD,
                        Instant.parse("2026-12-16T02:00:00Z"),
                        new MoneyView(930_000, "VND"),
                        "buyer@example.com",
                        "Nguyen Van A",
                        1);
        when(port.count(PAID_TODAY)).thenReturn(21L);
        when(port.findPage(PAID_TODAY, 20, 10)).thenReturn(List.of(row));

        Page<StaffOrderSummaryView> page = service.list(PAID_TODAY, 2, 10);

        assertThat(page.getContent()).containsExactly(row);
        assertThat(page.getTotalElements()).isEqualTo(21);
        assertThat(page.getTotalPages()).isEqualTo(3);
    }

    @Test
    void pagePastTheEnd_isEmpty_withoutReadingRows() {
        when(port.count(PAID_TODAY)).thenReturn(5L);

        Page<StaffOrderSummaryView> page = service.list(PAID_TODAY, 1, 10);

        assertThat(page.getContent()).isEmpty();
        assertThat(page.getTotalElements()).isEqualTo(5);
        verify(port, never()).findPage(org.mockito.ArgumentMatchers.any(), anyLong(), anyInt());
    }
}

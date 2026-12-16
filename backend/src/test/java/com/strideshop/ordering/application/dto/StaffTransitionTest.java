package com.strideshop.ordering.application.dto;

import static com.strideshop.ordering.application.dto.StaffTransition.CANCELLED;
import static com.strideshop.ordering.application.dto.StaffTransition.DELIVERED;
import static com.strideshop.ordering.application.dto.StaffTransition.PROCESSING;
import static com.strideshop.ordering.application.dto.StaffTransition.SHIPPED;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.strideshop.ordering.domain.model.OrderStatus;

/** WEB-16: the buttons staff get in each state; the web draws exactly these. */
class StaffTransitionTest {

    @Test
    void everyStatus_offersOnlyTheStepsStaffMayTake() {
        Map<OrderStatus, List<StaffTransition>> offered = new EnumMap<>(OrderStatus.class);
        for (OrderStatus status : OrderStatus.values()) {
            offered.put(status, StaffTransition.availableFrom(status));
        }

        assertThat(offered)
                .containsExactlyInAnyOrderEntriesOf(
                        Map.of(
                                // the money may be on its way: only the customer or the expiry job
                                OrderStatus.PENDING_PAYMENT, List.of(),
                                OrderStatus.CONFIRMED_COD, List.of(PROCESSING, CANCELLED),
                                OrderStatus.PAID, List.of(PROCESSING, CANCELLED),
                                OrderStatus.PROCESSING, List.of(SHIPPED, CANCELLED),
                                OrderStatus.SHIPPED, List.of(DELIVERED, CANCELLED),
                                OrderStatus.DELIVERED, List.of(),
                                OrderStatus.RETURN_REQUESTED, List.of(),
                                OrderStatus.RETURNED, List.of(),
                                OrderStatus.CANCELLED, List.of(),
                                OrderStatus.EXPIRED, List.of()));
    }
}

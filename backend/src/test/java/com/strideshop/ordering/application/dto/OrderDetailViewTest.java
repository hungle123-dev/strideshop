package com.strideshop.ordering.application.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderFixtures;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.payment.application.dto.RefundStatus;

/** ORD-13, BD-15: what someone holding only the order number and the email gets to see. */
class OrderDetailViewTest {

    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");

    @Test
    void masked_hidesPhoneStreetAndEmail_keepsWhatTheCustomerRecognises() {
        Order order = OrderFixtures.place(OrderFixtures.newOrder(PaymentMethod.COD), NOW);
        OrderDetailView full = OrderDetailView.from(order, RefundStatus.NONE);

        OrderDetailView masked = full.masked();

        OrderDetailView.Address address = masked.shippingAddress();
        assertThat(address.phone()).isNotEqualTo(full.shippingAddress().phone()).contains("*");
        assertThat(address.line1()).isEmpty();
        assertThat(address.line2()).isEmpty();
        assertThat(address.ward()).isEmpty();
        assertThat(address.district()).isEqualTo(full.shippingAddress().district());
        assertThat(address.province()).isEqualTo(full.shippingAddress().province());
        assertThat(masked.email()).isNotEqualTo(full.email()).contains("***@");
        // the order itself is all there
        assertThat(masked.lines()).isEqualTo(full.lines());
        assertThat(masked.total()).isEqualTo(full.total());
        assertThat(masked.status()).isEqualTo(full.status());
        assertThat(masked.statusHistory()).isEqualTo(full.statusHistory());
    }

    @Test
    void name_keepsTheGivenName_andInitials() {
        assertThat(OrderDetailView.Address.maskName("Tran Thi Lan")).isEqualTo("T. T. Lan");
        assertThat(OrderDetailView.Address.maskName(" Nguyễn   Văn  Hùng "))
                .isEqualTo("N. V. Hùng");
        assertThat(OrderDetailView.Address.maskName("Lan")).isEqualTo("Lan");
    }

    @Test
    void phone_keepsTwoDigitsEachEnd() {
        assertThat(OrderDetailView.Address.maskPhone("0901234567")).isEqualTo("09******67");
        assertThat(OrderDetailView.Address.maskPhone("0123")).isEqualTo("****");
    }
}

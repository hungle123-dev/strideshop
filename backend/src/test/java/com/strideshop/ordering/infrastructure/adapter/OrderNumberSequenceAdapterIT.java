package com.strideshop.ordering.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.support.IntegrationTest;

/** The year in SS-YYYY-NNNNNN is the shop's year (Asia/Ho_Chi_Minh), not the UTC one. */
@IntegrationTest
class OrderNumberSequenceAdapterIT {

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired JdbcClient jdbc;

    @Test
    void newYearsEveEveningInUtc_isAlreadyNextYearInVietnam() {
        Clock utcEvening = Clock.fixed(Instant.parse("2026-12-31T18:00:00Z"), ZoneOffset.UTC);

        OrderNumber number = new OrderNumberSequenceAdapter(jdbc, utcEvening, VIETNAM).next();

        assertThat(number.value()).startsWith("SS-2027-");
    }

    @Test
    void numbersComeFromTheSequence_soEachCallIsNew() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-01T00:00:00Z"), ZoneOffset.UTC);
        OrderNumberSequenceAdapter adapter = new OrderNumberSequenceAdapter(jdbc, clock, VIETNAM);

        assertThat(adapter.next()).isNotEqualTo(adapter.next());
    }
}

package com.strideshop;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.strideshop.support.IntegrationTest;

/** The whole application context starts and exposes only the operational endpoints (INF-05). */
@IntegrationTest
class StrideShopApplicationIT {

    @Autowired MockMvcTester mvc;
    @Autowired Clock clock;

    @Test
    void health_isUp() {
        assertThat(mvc.get().uri("/actuator/health"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status")
                .isEqualTo("UP");
    }

    @Test
    void info_showsBuildVersion() {
        assertThat(mvc.get().uri("/actuator/info"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.build.artifact")
                .isEqualTo("strideshop-backend");
    }

    @Test
    void otherActuatorEndpoints_areNotExposed() {
        assertThat(mvc.get().uri("/actuator/env")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/actuator/beans")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void clock_isUtc() {
        assertThat(clock.getZone()).isEqualTo(ZoneOffset.UTC);
    }
}

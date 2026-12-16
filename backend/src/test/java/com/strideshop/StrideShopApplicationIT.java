package com.strideshop;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthEndpointGroups;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.strideshop.support.IntegrationTest;

/**
 * The whole application context starts, exposes only the operational endpoints (INF-05), and
 * answers with problem+json, {@code X-Request-Id} and OpenAPI (CAT-08).
 */
@IntegrationTest
class StrideShopApplicationIT {

    @Autowired MockMvcTester mvc;
    @Autowired Clock clock;
    @Autowired HealthEndpointGroups healthGroups;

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
    void readiness_includesTheDatabase_livenessDoesNot() {
        assertThat(mvc.get().uri("/actuator/health/readiness")).hasStatusOk();
        assertThat(mvc.get().uri("/actuator/health/liveness")).hasStatusOk();

        assertThat(healthGroups.get("readiness").isMember("db")).isTrue();
        assertThat(healthGroups.get("liveness").isMember("db")).isFalse();
    }

    @Test
    void prometheus_countsRequestsPerRoute_andShowsTheConnectionPool() {
        assertThat(mvc.get().uri("/api/v1/categories/tree")).hasStatusOk();

        assertThat(mvc.get().uri("/actuator/prometheus"))
                .hasStatusOk()
                .bodyText()
                // theo route, không theo URL thật: mỗi sản phẩm một URL thì số chuỗi đo không có
                // giới hạn
                .containsPattern(
                        "http_server_requests_seconds_bucket\\{.*uri=\"/api/v1/categories/tree\",le=\"0.3\"")
                .contains("hikaricp_connections_active")
                .contains("jvm_memory_used_bytes");
    }

    @Test
    void otherActuatorEndpoints_areNotExposed() {
        assertThat(mvc.get().uri("/actuator/env")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/actuator/beans")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void everyResponse_carriesRequestId() {
        assertThat(mvc.get().uri("/actuator/health")).headers().containsHeader("X-Request-Id");
    }

    @Test
    void unknownApiRoute_returnsProblemJson() {
        assertThat(mvc.get().uri("/api/v1/products/a/b/c"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("NOT_FOUND");
    }

    @Test
    void openApi_isGenerated() {
        assertThat(mvc.get().uri("/v3/api-docs"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.openapi")
                .asString()
                .startsWith("3.");
    }

    @Test
    void swaggerUi_isOnlyOnLocalProfile() {
        assertThat(mvc.get().uri("/swagger-ui/index.html")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void clock_isUtc() {
        assertThat(clock.getZone()).isEqualTo(ZoneOffset.UTC);
    }
}

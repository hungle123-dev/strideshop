package com.strideshop;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.strideshop.support.IntegrationTest;

/**
 * Xuất OpenAPI ra {@code frontend/openapi.json}; frontend sinh types TypeScript từ file này (D-3,
 * WEB-01) nên CI frontend không cần backend chạy.
 *
 * <p>File luôn được ghi lại. Nếu nội dung đổi, test đỏ để nhắc commit file mới: chạy lại test là
 * xanh, còn trên CI (không commit được) thì đỏ cho tới khi file trong repo khớp API.
 */
@IntegrationTest
class OpenApiExportIT {

    static final Path OPENAPI_FILE = Path.of("..", "frontend", "openapi.json");

    @Autowired MockMvcTester mvc;

    @Test
    void openApiFile_matchesApi() throws IOException {
        String current =
                mvc.get()
                                .uri("/v3/api-docs")
                                .exchange()
                                .getResponse()
                                .getContentAsString(StandardCharsets.UTF_8)
                                .replace("\r\n", "\n")
                                .strip()
                        + "\n";
        String committed =
                Files.exists(OPENAPI_FILE)
                        ? Files.readString(OPENAPI_FILE, StandardCharsets.UTF_8)
                        : "";

        Files.writeString(OPENAPI_FILE, current, StandardCharsets.UTF_8);

        assertThat(committed)
                .as(
                        "frontend/openapi.json was stale and has been regenerated: commit it,"
                                + " then run `pnpm install` (gen:api) in frontend/")
                .isEqualTo(current);
    }
}

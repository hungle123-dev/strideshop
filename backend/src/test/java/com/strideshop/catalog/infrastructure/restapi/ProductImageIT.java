package com.strideshop.catalog.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;
import com.strideshop.catalog.application.dto.PresignedUpload;
import com.strideshop.catalog.application.port.driven.ImageStoragePort;
import com.strideshop.catalog.domain.model.ImageFormat;
import com.strideshop.catalog.domain.model.ImageKey;
import com.strideshop.catalog.infrastructure.adapter.S3ImageStorageAdapter;
import com.strideshop.catalog.infrastructure.config.ImageStorageProperties;
import com.strideshop.support.IntegrationTest;
import com.strideshop.support.SeaweedFsTestcontainer;

/**
 * ADM-02 acceptance (FR-ADM-01, images) on PostgreSQL and a real S3 API: an admin asks for an
 * upload URL, the "browser" sends the file straight to the storage, the image is attached and
 * customers see it. Not {@code @Transactional}; {@link #cleanUp()} deletes the rows.
 */
@IntegrationTest
class ProductImageIT {

    private static final byte[] PNG = image("89504E470D0A1A0A0000000D49484452");
    private static final byte[] WEBP = image("524946461A0000005745425056503820");
    private static final byte[] HTML =
            "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);

    @Autowired MockMvcTester mvc;
    @Autowired JwtEncoder encoder;
    @Autowired JdbcClient jdbc;
    @Autowired ImageStoragePort storage;
    @Autowired ImageStorageProperties properties;

    private final HttpClient browser = HttpClient.newHttpClient();

    private String token;
    private String product;
    private String colorway;

    @BeforeEach
    void productWithoutImages() {
        token = adminToken();
        String category =
                read(
                        call(HttpMethod.POST, "/categories", "{\"name\":\"Men\",\"sortOrder\":1}"),
                        "$.data.id");
        product =
                read(
                        call(
                                HttpMethod.POST,
                                "/products",
                                """
                                {"name": "Nova Dash", "line": "PERFORMANCE", "gender": "MEN",
                                 "categoryId": "%s", "promotionExcluded": false}
                                """
                                        .formatted(category)),
                        "$.data.id");
        colorway =
                read(
                        call(
                                HttpMethod.POST,
                                "/products/" + product + "/colorways",
                                """
                                {"version": 0, "code": "NOVA01", "colorName": "Red",
                                 "colorFamilies": ["red"],
                                 "listPrice": {"amount": 2000000, "currency": "VND"}}
                                """),
                        "$.data.colorways[0].id");
        assertThat(
                        call(
                                HttpMethod.POST,
                                "/colorways/" + colorway + "/skus",
                                "{\"version\":%d,\"sizeLabel\":\"42\",\"sizeOrder\":420}"
                                        .formatted(version())))
                .hasStatus(HttpStatus.CREATED);
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM inventory.stock_item").update();
        jdbc.sql("DELETE FROM catalog.product").update();
        jdbc.sql("DELETE FROM catalog.category").update();
    }

    @Test
    void uploadedImage_isAttached_published_andSeenByCustomers() throws Exception {
        MvcTestResult upload = requestUpload("image/webp", WEBP.length);
        String imageUrl = read(upload, "$.data.imageUrl");
        assertThat(Instant.parse(read(upload, "$.data.expiresAt")))
                .isBetween(Instant.now().plusSeconds(540), Instant.now().plusSeconds(610));
        assertThat(send(uploadUrl(upload), "image/webp", WEBP)).isEqualTo(200);

        MvcTestResult attached = changeImages(version(), imageUrl);

        assertThat(attached).hasStatusOk();
        assertThat(this.<List<String>>readList(attached, "$.data.colorways[0].images"))
                .containsExactly(imageUrl);
        assertThat(publish()).hasStatusOk();
        MvcTestResult list = mvc.get().uri("/api/v1/products").exchange();
        assertThat(this.<String>read(list, "$.content[0].imageUrl")).isEqualTo(imageUrl);

        // what the web's /media route does: an anonymous read of the same file
        HttpResponse<byte[]> file =
                browser.send(
                        HttpRequest.newBuilder(objectUri(imageUrl)).build(),
                        HttpResponse.BodyHandlers.ofByteArray());
        assertThat(file.body()).isEqualTo(WEBP);
        assertThat(file.headers().firstValue("Content-Type")).contains("image/webp");
    }

    @Test
    void images_areReorderedAndRemoved_byASingleList() throws Exception {
        String first = uploaded(PNG);
        String second = uploaded(PNG);
        String third = uploaded(PNG);
        assertThat(changeImages(version(), first, second, third)).hasStatusOk();

        MvcTestResult changed = changeImages(version(), third, first);

        assertThat(changed).hasStatusOk();
        assertThat(this.<List<String>>readList(changed, "$.data.colorways[0].images"))
                .containsExactly(third, first);
        assertThat(
                        jdbc.sql("SELECT url FROM catalog.colorway_image ORDER BY position")
                                .query(String.class)
                                .list())
                .containsExactly(third, first);
        // an order placed earlier may still show it
        assertThat(storage.find(ImageKey.fromUrl(second).orElseThrow())).isPresent();
    }

    /** The URL is good for exactly the file that was announced. */
    @Test
    void storage_refusesAnotherTypeOrSize() throws Exception {
        URI url = uploadUrl(requestUpload("image/png", PNG.length));

        assertThat(send(url, "text/html", PNG)).isEqualTo(403);
        assertThat(send(url, "image/png", Arrays.copyOf(PNG, PNG.length + 1))).isEqualTo(403);
        assertThat(send(URI.create(url.toString().replace(".png", ".jpg")), "image/png", PNG))
                .isEqualTo(403);
        assertThat(send(URI.create(url.toString().split("\\?")[0]), "image/png", PNG))
                .isEqualTo(403);
        assertThat(send(url, "image/png", PNG)).isEqualTo(200);
    }

    @Test
    void storage_refusesAnExpiredUrl() throws Exception {
        ImageStorageProperties oneSecond = new ImageStorageProperties();
        BeanUtils.copyProperties(properties, oneSecond);
        oneSecond.setUploadTtl(Duration.ofSeconds(1));
        try (S3ImageStorageAdapter shortLived = new S3ImageStorageAdapter(oneSecond)) {
            PresignedUpload upload =
                    shortLived.presignUpload(ImageKey.generate(ImageFormat.PNG), PNG.length);
            Thread.sleep(2_500);

            assertThat(send(upload.url(), "image/png", PNG)).isEqualTo(403);
        }
    }

    /** The browser asks first (CORS preflight): only the shop's own pages may upload. */
    @ParameterizedTest
    @CsvSource({SeaweedFsTestcontainer.WEB_ORIGIN + ", true", "https://evil.example, false"})
    void storage_letsOnlyTheShopUploadFromABrowser(String origin, boolean allowed)
            throws Exception {
        // a raw socket: the JDK client refuses to set the Origin header
        Socket socket =
                new Socket(
                        URI.create(properties.getEndpoint()).getHost(),
                        URI.create(properties.getEndpoint()).getPort());
        try (socket) {
            String request =
                    "OPTIONS /%s/products/x.png HTTP/1.1\r\nHost: localhost\r\nOrigin: %s\r\n"
                                    .formatted(properties.getBucket(), origin)
                            + "Access-Control-Request-Method: PUT\r\n"
                            + "Access-Control-Request-Headers: content-type\r\n"
                            + "Connection: close\r\n\r\n";
            socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
            String answer =
                    new String(socket.getInputStream().readAllBytes(), StandardCharsets.US_ASCII);

            assertThat(answer.contains("Access-Control-Allow-Origin: " + origin))
                    .isEqualTo(allowed);
        }
    }

    @Test
    void imageNotUploadedYet_is409() {
        String imageUrl = read(requestUpload("image/png", PNG.length), "$.data.imageUrl");

        assertCode(changeImages(version(), imageUrl), HttpStatus.CONFLICT, "IMAGE_NOT_UPLOADED");
    }

    /** The content type is only what the sender claims; the content decides. */
    @Test
    void pageDisguisedAsAnImage_isRefused() throws Exception {
        assertInvalid(changeImages(version(), uploaded(HTML)));
        assertThat(
                        jdbc.sql("SELECT count(*) FROM catalog.colorway_image")
                                .query(Integer.class)
                                .single())
                .isZero();
    }

    @Test
    void addressOutsideTheStorage_isRefused() {
        assertInvalid(changeImages(version(), "https://evil.example/shoe.png"));
    }

    @ParameterizedTest
    @CsvSource({
        "image/svg+xml, 100, INVALID_IMAGE",
        "image/png, 0, VALIDATION_FAILED",
        "image/png, 5242881, VALIDATION_FAILED"
    })
    void wrongTypeOrSize_getsNoUploadUrl(String contentType, long size, String code) {
        assertCode(requestUpload(contentType, size), HttpStatus.BAD_REQUEST, code);
    }

    @Test
    void lastImageOfAColorwayOnSale_cannotBeRemoved() throws Exception {
        assertThat(changeImages(version(), uploaded(PNG))).hasStatusOk();
        assertThat(publish()).hasStatusOk();

        assertCode(changeImages(version()), HttpStatus.CONFLICT, "COLORWAY_NOT_READY");
    }

    @Test
    void staleVersion_is409_andUnknownColorway404() throws Exception {
        String imageUrl = uploaded(PNG);
        long stale = version();
        assertThat(changeImages(stale, imageUrl)).hasStatusOk();

        assertCode(changeImages(stale), HttpStatus.CONFLICT, "CONCURRENT_MODIFICATION");
        assertCode(
                call(
                        HttpMethod.PUT,
                        "/colorways/" + UUID.randomUUID() + "/images",
                        "{\"version\":0,\"images\":[]}"),
                HttpStatus.NOT_FOUND,
                "COLORWAY_NOT_FOUND");
    }

    /** Refused before the storage is asked once per image. */
    @Test
    void moreThanTenImages_areRefusedWithoutAskingTheStorage() {
        String[] eleven =
                Stream.generate(() -> ImageKey.generate(ImageFormat.PNG).toUrl())
                        .limit(11)
                        .toArray(String[]::new);

        assertCode(changeImages(version(), eleven), HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
    }

    // ---- what the admin's browser does

    private MvcTestResult requestUpload(String contentType, long size) {
        return call(
                HttpMethod.POST,
                "/media/presigned-upload",
                "{\"contentType\":\"%s\",\"sizeBytes\":%d}".formatted(contentType, size));
    }

    private URI uploadUrl(MvcTestResult upload) {
        assertThat(upload).hasStatusOk();
        return URI.create(read(upload, "$.data.uploadUrl"));
    }

    private int send(URI url, String contentType, byte[] content)
            throws IOException, InterruptedException {
        return browser.send(
                        HttpRequest.newBuilder(url)
                                .header("Content-Type", contentType)
                                .PUT(HttpRequest.BodyPublishers.ofByteArray(content))
                                .build(),
                        HttpResponse.BodyHandlers.discarding())
                .statusCode();
    }

    /** Uploads {@code content} as a PNG and returns its address. */
    private String uploaded(byte[] content) throws IOException, InterruptedException {
        MvcTestResult upload = requestUpload("image/png", content.length);
        assertThat(send(uploadUrl(upload), "image/png", content)).isEqualTo(200);
        return read(upload, "$.data.imageUrl");
    }

    private MvcTestResult changeImages(long version, String... images) {
        String list =
                Arrays.stream(images)
                        .map(url -> "\"" + url + "\"")
                        .collect(Collectors.joining(","));
        return call(
                HttpMethod.PUT,
                "/colorways/" + colorway + "/images",
                "{\"version\":" + version + ",\"images\":[" + list + "]}");
    }

    private MvcTestResult publish() {
        return call(
                HttpMethod.POST,
                "/products/" + product + "/publish",
                "{\"version\":" + version() + "}");
    }

    private long version() {
        Number version = read(call(HttpMethod.GET, "/products/" + product, ""), "$.data.version");
        return version.longValue();
    }

    private URI objectUri(String imageUrl) {
        return URI.create(
                properties.getEndpoint()
                        + "/"
                        + properties.getBucket()
                        + "/"
                        + ImageKey.fromUrl(imageUrl).orElseThrow().getValue());
    }

    private MvcTestResult call(HttpMethod method, String path, String body) {
        return mvc.method(method)
                .uri("/api/v1/admin" + path)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
    }

    private <T> T read(MvcTestResult result, String path) {
        return JsonPath.read(
                new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8),
                path);
    }

    private <T> T readList(MvcTestResult result, String path) {
        return read(result, path);
    }

    private void assertInvalid(MvcTestResult result) {
        assertCode(result, HttpStatus.BAD_REQUEST, "INVALID_IMAGE");
    }

    private void assertCode(MvcTestResult result, HttpStatus status, String code) {
        assertThat(result).hasStatus(status);
        assertThat(this.<String>read(result, "$.code")).isEqualTo(code);
    }

    /** The first bytes of a real image, padded to a believable size. */
    private static byte[] image(String head) {
        return Arrays.copyOf(HexFormat.of().parseHex(head), 2_000);
    }

    private String adminToken() {
        Instant now = Instant.now();
        return encoder.encode(
                        JwtEncoderParameters.from(
                                JwtClaimsSet.builder()
                                        .issuer("strideshop")
                                        .subject(UUID.randomUUID().toString())
                                        .claim("roles", List.of("ADMIN"))
                                        .issuedAt(now)
                                        .expiresAt(now.plusSeconds(900))
                                        .build()))
                .getTokenValue();
    }
}

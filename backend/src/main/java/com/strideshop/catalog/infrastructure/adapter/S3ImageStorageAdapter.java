package com.strideshop.catalog.infrastructure.adapter;

import java.net.URI;
import java.util.Optional;

import com.strideshop.catalog.application.dto.PresignedUpload;
import com.strideshop.catalog.application.dto.StoredImage;
import com.strideshop.catalog.application.port.driven.ImageStoragePort;
import com.strideshop.catalog.domain.exception.ImageStorageUnavailableException;
import com.strideshop.catalog.domain.model.ImageFormat;
import com.strideshop.catalog.domain.model.ImageKey;
import com.strideshop.catalog.infrastructure.config.ImageStorageProperties;

import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

/** Kho ảnh qua API S3 (ADM-02): SeaweedFS, Cloudflare R2 hay S3 đều dùng được. */
@Slf4j
public class S3ImageStorageAdapter implements ImageStoragePort, AutoCloseable {

    private final ImageStorageProperties properties;
    private final S3Client client;
    private final S3Presigner presigner;

    public S3ImageStorageAdapter(ImageStorageProperties properties) {
        this.properties = properties;
        StaticCredentialsProvider credentials =
                StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(
                                properties.getAccessKeyId(), properties.getSecretAccessKey()));
        Region region = Region.of(properties.getRegion());
        client =
                S3Client.builder()
                        .endpointOverride(URI.create(properties.getEndpoint()))
                        .region(region)
                        .credentialsProvider(credentials)
                        // <endpoint>/<bucket>/<key>: không cần DNS riêng cho từng bucket
                        .forcePathStyle(true)
                        // checksum riêng của AWS: không phải kho S3 nào cũng hiểu
                        .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                        .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                        .httpClientBuilder(
                                UrlConnectionHttpClient.builder()
                                        .connectionTimeout(properties.getConnectTimeout())
                                        .socketTimeout(properties.getReadTimeout()))
                        .build();
        String uploadEndpoint =
                properties.getUploadEndpoint().isBlank()
                        ? properties.getEndpoint()
                        : properties.getUploadEndpoint();
        presigner =
                S3Presigner.builder()
                        .endpointOverride(URI.create(uploadEndpoint))
                        .region(region)
                        .credentialsProvider(credentials)
                        .serviceConfiguration(
                                S3Configuration.builder().pathStyleAccessEnabled(true).build())
                        .build();
    }

    /**
     * Ký tại chỗ, không gọi mạng. {@code Content-Type} và {@code Content-Length} nằm trong chữ ký:
     * tải loại khác hay file to hơn đã xin thì kho từ chối.
     */
    @Override
    public PresignedUpload presignUpload(ImageKey key, long sizeBytes) {
        PresignedPutObjectRequest signed =
                presigner.presignPutObject(
                        presign ->
                                presign.signatureDuration(properties.getUploadTtl())
                                        .putObjectRequest(
                                                put ->
                                                        put.bucket(properties.getBucket())
                                                                .key(key.getValue())
                                                                .contentType(
                                                                        key.getFormat()
                                                                                .getContentType())
                                                                .contentLength(sizeBytes)));
        return new PresignedUpload(URI.create(signed.url().toString()), signed.expiration());
    }

    @Override
    public Optional<StoredImage> find(ImageKey key) {
        try {
            ResponseBytes<GetObjectResponse> head =
                    client.getObjectAsBytes(
                            get ->
                                    get.bucket(properties.getBucket())
                                            .key(key.getValue())
                                            .range("bytes=0-" + (ImageFormat.HEAD_BYTES - 1)));
            return Optional.of(
                    new StoredImage(totalSize(head.response()), head.asByteArrayUnsafe()));
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        } catch (SdkException e) {
            log.error("catalog.images.storage-failed key={}", key.getValue(), e);
            throw new ImageStorageUnavailableException("Image storage did not answer");
        }
    }

    /** {@code Content-Range: bytes 0-11/34567} → 34567. */
    private static long totalSize(GetObjectResponse response) {
        String range = response.contentRange();
        return range == null
                ? response.contentLength()
                : Long.parseLong(range.substring(range.lastIndexOf('/') + 1));
    }

    @Override
    public void close() {
        client.close();
        presigner.close();
    }
}
